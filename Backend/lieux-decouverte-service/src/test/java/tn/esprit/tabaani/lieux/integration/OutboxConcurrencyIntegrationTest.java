package tn.esprit.tabaani.lieux.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import tn.esprit.tabaani.lieux.entities.OutboxEvent;
import tn.esprit.tabaani.lieux.repositories.OutboxEventRepository;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "outbox.publisher.enabled=false"
)
@ActiveProfiles("integration")
class OutboxConcurrencyIntegrationTest {

    @Autowired
    private OutboxEventRepository outboxRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void preparerDonnees() {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "tabaani_lieux_test",
                database,
                "Les tests doivent utiliser la base dediee."
        );

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        // Nettoyage uniquement dans la base de test.
        outboxRepository.deleteAllInBatch();
    }

    // ==========================================
    // TEST 1 : IGNORER LES LIGNES VERROUILLEES
    // ==========================================

    @Test
    void doitIgnorerLesEvenementsVerrouilles()
            throws Exception {

        creerEvenements(10);

        verifierLotsConcurrents(10, 0);

        assertEquals(
                10L,
                outboxRepository.countByPublishedAtIsNull()
        );
    }

    // ==========================================
    // TEST 2 : DEUX LOTS DISTINCTS
    // ==========================================

    @Test
    void doitDistribuerDesLotsDistincts()
            throws Exception {

        creerEvenements(40);

        verifierLotsConcurrents(20, 20);

        assertEquals(
                40L,
                outboxRepository.countByPublishedAtIsNull()
        );
    }

    // ==========================================
    // TEST 3 : LIBERATION APRES ROLLBACK
    // ==========================================

    @Test
    void doitLibererLesEvenementsApresRollback() {

        creerEvenements(1);

        transactionTemplate.executeWithoutResult(status -> {

            List<OutboxEvent> evenements =
                    outboxRepository.trouverEvenementsEnAttente(
                            LocalDateTime.now()
                    );

            assertEquals(1, evenements.size());

            evenements.get(0).marquerPublie();

            outboxRepository.flush();

            // Annulation volontaire de la transaction.
            status.setRollbackOnly();
        });

        List<String> evenementsDisponibles =
                recupererIdentifiants();

        assertNotNull(evenementsDisponibles);

        assertEquals(
                1,
                evenementsDisponibles.size()
        );

        OutboxEvent evenement = outboxRepository.findById(
                evenementsDisponibles.get(0)
        ).orElseThrow();

        assertFalse(evenement.estPublie());
        assertEquals(0, evenement.getAttempts());
        assertNull(evenement.getPublishedAt());
    }

    // ==========================================
    // TEST 4 : EXCLURE LES EVENEMENTS PUBLIES
    // ==========================================

    @Test
    void neDoitPasSelectionnerUnEvenementPublie() {

        creerEvenements(1);

        transactionTemplate.executeWithoutResult(status -> {

            List<OutboxEvent> evenements =
                    outboxRepository.trouverEvenementsEnAttente(
                            LocalDateTime.now()
                    );

            assertEquals(1, evenements.size());

            evenements.get(0).marquerPublie();

            outboxRepository.flush();
        });

        List<String> evenementsDisponibles =
                recupererIdentifiants();

        assertNotNull(evenementsDisponibles);

        assertTrue(evenementsDisponibles.isEmpty());

        assertEquals(
                0L,
                outboxRepository.countByPublishedAtIsNull()
        );

        assertEquals(
                1L,
                outboxRepository.countByPublishedAtIsNotNull()
        );
    }

    // ==========================================
    // SIMULATION DE DEUX TRANSACTIONS CONCURRENTES
    // ==========================================

    private void verifierLotsConcurrents(
            int tailleLotA,
            int tailleLotB
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch lignesVerrouillees =
                new CountDownLatch(1);

        CountDownLatch libererTransactionA =
                new CountDownLatch(1);

        try {

            // TRANSACTION A
            Future<List<String>> futureA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                List<String> ids =
                                        outboxRepository
                                                .trouverEvenementsEnAttente(
                                                        LocalDateTime.now()
                                                )
                                                .stream()
                                                .map(OutboxEvent::getEventId)
                                                .toList();

                                // Les lignes sont verrouillees.
                                lignesVerrouillees.countDown();

                                // Garder la transaction ouverte.
                                attendreSignal(
                                        libererTransactionA,
                                        20
                                );

                                return ids;
                            })
                    );

            assertTrue(
                    lignesVerrouillees.await(
                            10,
                            TimeUnit.SECONDS
                    ),
                    "La transaction A doit verrouiller les lignes."
            );

            // TRANSACTION B
            Future<List<String>> futureB =
                    executor.submit(
                            this::recupererIdentifiants
                    );

            // B doit terminer avant la liberation de A.
            List<String> lotB =
                    futureB.get(5, TimeUnit.SECONDS);

            assertNotNull(lotB);

            assertEquals(
                    tailleLotB,
                    lotB.size()
            );

            assertFalse(
                    futureA.isDone(),
                    "La transaction A doit rester ouverte."
            );

            // Liberation des verrous de A.
            libererTransactionA.countDown();

            List<String> lotA =
                    futureA.get(10, TimeUnit.SECONDS);

            assertNotNull(lotA);

            assertEquals(
                    tailleLotA,
                    lotA.size()
            );

            Set<String> intersection =
                    new HashSet<>(lotA);

            intersection.retainAll(lotB);

            assertTrue(
                    intersection.isEmpty(),
                    "Les deux transactions ne doivent pas "
                            + "selectionner les memes evenements."
            );

            System.out.println(
                    "Transaction A : "
                            + lotA.size()
                            + " evenement(s)"
            );

            System.out.println(
                    "Transaction B : "
                            + lotB.size()
                            + " evenement(s)"
            );

            System.out.println(
                    "Evenements communs : "
                            + intersection.size()
            );

        } finally {

            libererTransactionA.countDown();

            executor.shutdownNow();

            executor.awaitTermination(
                    10,
                    TimeUnit.SECONDS
            );
        }
    }

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private List<String> recupererIdentifiants() {

        return transactionTemplate.execute(status ->
                outboxRepository
                        .trouverEvenementsEnAttente(
                                LocalDateTime.now()
                        )
                        .stream()
                        .map(OutboxEvent::getEventId)
                        .toList()
        );
    }

    private void creerEvenements(int nombre) {

        transactionTemplate.executeWithoutResult(status -> {

            for (int i = 1; i <= nombre; i++) {

                String eventId =
                        UUID.randomUUID().toString();

                String payload = """
                        {
                            "eventId": "%s",
                            "typeEvenement":
                                "LIEU_FERME_TEMPORAIREMENT",
                            "lieuId": 2,
                            "fermetureId": %d,
                            "motif": "TEST CONTENTION F6"
                        }
                        """.formatted(eventId, i);

                OutboxEvent evenement = new OutboxEvent(
                        eventId,
                        "LIEU_FERME_TEMPORAIREMENT",
                        "lieuFermeQueue",
                        payload
                );

                outboxRepository.save(evenement);
            }

            outboxRepository.flush();
        });
    }

    private void attendreSignal(
            CountDownLatch latch,
            long secondes
    ) {

        try {

            if (!latch.await(
                    secondes,
                    TimeUnit.SECONDS
            )) {
                throw new IllegalStateException(
                        "Delai d'attente depasse."
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Transaction interrompue.",
                    exception
            );
        }
    }
}