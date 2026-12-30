
package tn.esprit.tabaani.lieux.integration;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;
import tn.esprit.tabaani.lieux.repositories.OffreCovoiturageRepository;
import tn.esprit.tabaani.lieux.repositories.EvenementTrajetTraiteRepository;
import tn.esprit.tabaani.lieux.services.OffreCovoiturageService;
import tn.esprit.tabaani.lieux.services.VerrouA1Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut.*;
import static tn.esprit.tabaani.lieux.services.OffreCovoiturageService.ResultatTraitement.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/tabaani_lieux_test",
                "spring.rabbitmq.listener.simple.auto-startup=false",
                "spring.rabbitmq.listener.direct.auto-startup=false",
                "outbox.publisher.enabled=false"
        }
)
@ActiveProfiles("integration")
class OffreCovoiturageConcurrencyIntegrationTest {

    @Autowired
    private OffreCovoiturageService service;

    @Autowired
    private VerrouA1Service verrouService;

    @Autowired
    private OffreCovoiturageRepository offreRepository;

    @Autowired
    private EvenementTrajetTraiteRepository evenementRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private LocalDateTime depart;
    private LocalDateTime arrivee;

    private static final Long TRAJET_A = 9000001L;
    private static final Long TRAJET_B = 9000002L;

    @BeforeEach
    void preparerDonnees() {

        assertEquals(
                "tabaani_lieux_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                ),
                "Utiliser uniquement la base de test."
        );

        evenementRepository.deleteAllInBatch();
        offreRepository.deleteAllInBatch();

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setTimeout(30);

        depart = LocalDateTime
                .now(ZoneId.of("Africa/Tunis"))
                .plusDays(30)
                .withHour(8)
                .withMinute(0)
                .withSecond(0)
                .withNano(0);

        arrivee = depart.plusHours(3);
    }

    // ==========================================
    // TEST 1 - 20 doublons simultanes
    // ==========================================

    @Test
    void vingtDoublonsUneSeuleApplication()
            throws Exception {

        TrajetEvent event = creation(
                TRAJET_A, 100L
        );

        List<TrajetEvent> evenements =
                Collections.nCopies(20, event);

        var resultats =
                traiterEnParallele(evenements);

        assertEquals(
                1L,
                resultats.stream()
                        .filter(r -> r == APPLIQUE)
                        .count()
        );

        assertEquals(
                19L,
                resultats.stream()
                        .filter(r -> r == DOUBLON_IGNORE)
                        .count()
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());

        assertEquals(
                100L,
                consulter(TRAJET_A)
                        .getDerniereVersion()
        );

        System.out.println(
                "A1 TEST 1 : 20 messages, "
                        + "1 application, 19 doublons ignores."
        );
    }

    // ==========================================
    // TEST 2 - Versions concurrentes
    // ==========================================

    @Test
    void vingtVersionsConserventVersionMaximale()
            throws Exception {

        List<TrajetEvent> evenements =
                new ArrayList<>();

        for (long version = 1; version <= 20; version++) {

            evenements.add(evenement(
                    UUID.randomUUID(),
                    TRAJET_A,
                    version,
                    TRAJET_MODIFIE,
                    PROGRAMME,
                    5,
                    BigDecimal.valueOf(version),
                    true,
                    null
            ));
        }

        Collections.shuffle(
                evenements,
                new Random(42)
        );

        var resultats =
                traiterEnParallele(evenements);

        OffreCovoiturage offre =
                consulter(TRAJET_A);

        assertEquals(
                20L,
                offre.getDerniereVersion()
        );

        assertEquals(
                0,
                offre.getPrixParPlace()
                        .compareTo(
                                new BigDecimal("20.00")
                        )
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(20L, evenementRepository.count());

        long appliques = resultats.stream()
                .filter(r -> r == APPLIQUE)
                .count();

        long anciens = resultats.stream()
                .filter(r -> r == VERSION_ANCIENNE_IGNOREE)
                .count();

        assertEquals(20L, appliques + anciens);

        assertTrue(appliques >= 1);

        assertEquals(
                appliques,
                evenementRepository.countByAppliqueTrue()
        );

        assertEquals(
                anciens,
                evenementRepository.countByAppliqueFalse()
        );

        System.out.println(
                "A1 TEST 2 : version finale = 20"
        );
    }

    // ==========================================
    // TEST 3 - Trajets independants
    // ==========================================

    @Test
    void vingtTrajetsTraitesIndependamment()
            throws Exception {

        List<TrajetEvent> evenements =
                new ArrayList<>();

        for (long i = 1; i <= 20; i++) {

            evenements.add(
                    creation(9100000L + i, i)
            );
        }

        var resultats =
                traiterEnParallele(evenements);

        assertTrue(
                resultats.stream()
                        .allMatch(r -> r == APPLIQUE)
        );

        assertEquals(20L, offreRepository.count());

        assertEquals(20L, evenementRepository.count());

        for (long i = 1; i <= 20; i++) {

            assertEquals(
                    i,
                    consulter(9100000L + i)
                            .getDerniereVersion()
            );
        }

        System.out.println(
                "A1 TEST 3 : 20 trajets independants."
        );
    }

    // ==========================================
    // TEST 4 - Blocage reel sur le meme trajet
    // ==========================================

    @Test
    void memeTrajetDoitBloquerTransactionConcurrente()
            throws Exception {

        TrajetEvent eventA =
                creation(TRAJET_A, 100L);

        TrajetEvent eventB =
                creation(TRAJET_A, 101L);

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(eventA),
                () -> service.traiterEvenement(eventB),
                true,
                false
        );

        assertEquals(
                APPLIQUE,
                resultats.a()
        );

        assertEquals(
                APPLIQUE,
                resultats.b()
        );

        assertEquals(
                101L,
                consulter(TRAJET_A)
                        .getDerniereVersion()
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        System.out.println(
                "A1 TEST 4 : blocage PostgreSQL valide."
        );
    }

    // ==========================================
    // TEST 5 - Absence de blocage entre trajets
    // ==========================================

    @Test
    void trajetsDifferentsNeDoiventPasSeBloquer()
            throws Exception {

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(
                        creation(TRAJET_A, 100L)
                ),
                () -> service.traiterEvenement(
                        creation(TRAJET_B, 100L)
                ),
                false,
                false
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(APPLIQUE, resultats.b());

        assertEquals(2L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        System.out.println(
                "A1 TEST 5 : traitement independant valide."
        );
    }

    // ==========================================
    // TEST 6 - Annulation et ancienne modification
    // ==========================================

    @Test
    void ancienneModificationNeReactivePasAnnulation()
            throws Exception {

        service.traiterEvenement(
                creation(TRAJET_A, 100L)
        );

        TrajetEvent annulation = evenement(
                UUID.randomUUID(),
                TRAJET_A,
                150L,
                TRAJET_ANNULE,
                ANNULE,
                5,
                new BigDecimal("25.00"),
                false,
                "ANNULE"
        );

        TrajetEvent ancienneModification = evenement(
                UUID.randomUUID(),
                TRAJET_A,
                120L,
                TRAJET_MODIFIE,
                PROGRAMME,
                4,
                new BigDecimal("10.00"),
                true,
                null
        );

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(annulation),
                () -> service.traiterEvenement(
                        ancienneModification
                ),
                true,
                false
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                resultats.b()
        );

        OffreCovoiturage offre =
                consulter(TRAJET_A);

        assertEquals(ANNULE, offre.getStatut());

        assertFalse(offre.isOffreDisponible());

        assertEquals(
                150L,
                offre.getDerniereVersion()
        );

        assertTrue(rechercher().isEmpty());

        assertEquals(3L, evenementRepository.count());

        System.out.println(
                "A1 TEST 6 : annulation preservee."
        );
    }

    // ==========================================
    // TEST 7 - Suppression et ancienne creation
    // ==========================================

    @Test
    void ancienneCreationNeReactivePasSuppression()
            throws Exception {

        TrajetEvent suppression = evenement(
                UUID.randomUUID(),
                TRAJET_A,
                200L,
                TRAJET_SUPPRIME,
                PROGRAMME,
                5,
                new BigDecimal("25.00"),
                false,
                "SUPPRIME"
        );

        TrajetEvent ancienneCreation =
                creation(TRAJET_A, 100L);

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(suppression),
                () -> service.traiterEvenement(
                        ancienneCreation
                ),
                true,
                false
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                resultats.b()
        );

        OffreCovoiturage offre =
                consulter(TRAJET_A);

        assertTrue(offre.isSupprime());

        assertFalse(offre.isOffreDisponible());

        assertEquals(
                200L,
                offre.getDerniereVersion()
        );

        assertTrue(rechercher().isEmpty());

        assertEquals(1L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        System.out.println(
                "A1 TEST 7 : suppression preservee."
        );
    }

    // ==========================================
    // TEST 8 - Collision EventId concurrente
    // ==========================================

    @Test
    void collisionEventIdConcurrenteRejetee()
            throws Exception {

        UUID eventId = UUID.randomUUID();

        TrajetEvent eventA = evenement(
                eventId,
                TRAJET_A,
                100L,
                TRAJET_CREE,
                PROGRAMME,
                5,
                new BigDecimal("25.00"),
                true,
                null
        );

        TrajetEvent eventB = evenement(
                eventId,
                TRAJET_B,
                100L,
                TRAJET_CREE,
                PROGRAMME,
                5,
                new BigDecimal("25.00"),
                true,
                null
        );

        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> executerDeuxTransactions(
                        () -> service.traiterEvenement(eventA),
                        () -> service.traiterEvenement(eventB),
                        true,
                        false
                )
        );

        IllegalArgumentException cause =
                assertInstanceOf(
                        IllegalArgumentException.class,
                        exception.getCause()
                );

        assertTrue(
                cause.getMessage()
                        .contains("Collision EventId")
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());

        assertTrue(
                offreRepository.existsById(TRAJET_A)
        );

        assertFalse(
                offreRepository.existsById(TRAJET_B)
        );

        assertEquals(
                TRAJET_A,
                evenementRepository.findById(eventId)
                        .orElseThrow()
                        .getTrajetId()
        );

        System.out.println(
                "A1 TEST 8 : collision concurrente rejetee."
        );
    }

    // ==========================================
    // TEST 9 - Rollback puis reprise du doublon
    // ==========================================

    @Test
    void rollbackPermetRetraitementMemeEvenement()
            throws Exception {

        TrajetEvent event =
                creation(TRAJET_A, 100L);

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(event),
                () -> service.traiterEvenement(event),
                true,
                true
        );

        assertEquals(APPLIQUE, resultats.a());

        // A a effectue un rollback.
        // B doit donc appliquer le message.

        assertEquals(APPLIQUE, resultats.b());

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());

        assertEquals(
                100L,
                consulter(TRAJET_A)
                        .getDerniereVersion()
        );

        assertTrue(
                evenementRepository.findById(
                        event.eventId()
                ).orElseThrow().isApplique()
        );

        System.out.println(
                "A1 TEST 9 : reprise apres rollback validee."
        );
    }

    // ==========================================
    // TEST 10 - Rollback d'une version recente
    // ==========================================

    @Test
    void versionAnnuleeParRollbackNeBloquePasAutreVersion()
            throws Exception {

        service.traiterEvenement(
                creation(TRAJET_A, 100L)
        );

        TrajetEvent eventA =
                creation(TRAJET_A, 200L);

        TrajetEvent eventB =
                creation(TRAJET_A, 150L);

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(eventA),
                () -> service.traiterEvenement(eventB),
                true,
                true
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(APPLIQUE, resultats.b());

        assertEquals(
                150L,
                consulter(TRAJET_A)
                        .getDerniereVersion()
        );

        assertFalse(
                evenementRepository.existsById(
                        eventA.eventId()
                )
        );

        assertTrue(
                evenementRepository.existsById(
                        eventB.eventId()
                )
        );

        assertEquals(2L, evenementRepository.count());

        System.out.println(
                "A1 TEST 10 : version rollback ignoree."
        );
    }

    // ==========================================
    // TEST 11 - Versions identiques concurrentes
    // ==========================================

    @Test
    void memeVersionAvecEventIdsDifferents()
            throws Exception {

        TrajetEvent eventA =
                creation(TRAJET_A, 100L);

        TrajetEvent eventB =
                creation(TRAJET_A, 100L);

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(eventA),
                () -> service.traiterEvenement(eventB),
                true,
                false
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                resultats.b()
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        assertEquals(
                1L,
                evenementRepository.countByAppliqueTrue()
        );

        assertEquals(
                1L,
                evenementRepository.countByAppliqueFalse()
        );

        assertEquals(
                eventA.eventId(),
                consulter(TRAJET_A)
                        .getDernierEventId()
        );

        System.out.println(
                "A1 TEST 11 : version identique ignoree."
        );
    }

    // ==========================================
    // TEST 12 - Liberation directe du verrou
    // ==========================================

    @Test
    void verrouTrajetLibereApresRollback()
            throws Exception {

        var resultats = executerDeuxTransactions(
                () -> {

                    verrouService.verrouillerTrajet(
                            TRAJET_A
                    );

                    return true;
                },
                () -> {

                    verrouService.verrouillerTrajet(
                            TRAJET_A
                    );

                    return true;
                },
                true,
                true
        );

        assertTrue(resultats.a());

        assertTrue(resultats.b());

        assertEquals(0L, offreRepository.count());

        assertEquals(0L, evenementRepository.count());

        System.out.println(
                "A1 TEST 12 : verrou libere apres rollback."
        );
    }

    // ==========================================
    // TEST 13 - Disponibilite concurrente
    // ==========================================

    @Test
    void derniereDisponibiliteDoitEtreConservee()
            throws Exception {

        service.traiterEvenement(
                creation(TRAJET_A, 100L)
        );

        TrajetEvent complet = evenement(
                UUID.randomUUID(),
                TRAJET_A,
                110L,
                DISPONIBILITE_MODIFIEE,
                COMPLET,
                0,
                new BigDecimal("25.00"),
                false,
                "COMPLET"
        );

        TrajetEvent disponible = evenement(
                UUID.randomUUID(),
                TRAJET_A,
                120L,
                DISPONIBILITE_MODIFIEE,
                PROGRAMME,
                4,
                new BigDecimal("25.00"),
                true,
                null
        );

        var resultats = executerDeuxTransactions(
                () -> service.traiterEvenement(disponible),
                () -> service.traiterEvenement(complet),
                true,
                false
        );

        assertEquals(APPLIQUE, resultats.a());

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                resultats.b()
        );

        OffreCovoiturage offre =
                consulter(TRAJET_A);

        assertTrue(offre.isOffreDisponible());

        assertEquals(PROGRAMME, offre.getStatut());

        assertEquals(4, offre.getPlacesDisponibles());

        assertEquals(
                120L,
                offre.getDerniereVersion()
        );

        assertEquals(1, rechercher().size());

        System.out.println(
                "A1 TEST 13 : disponibilite recente preservee."
        );
    }

    // ==========================================
    // EXECUTION DE PLUSIEURS EVENEMENTS
    // ==========================================

    private List<OffreCovoiturageService.ResultatTraitement>
    traiterEnParallele(
            List<TrajetEvent> evenements
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(
                        evenements.size()
                );

        CountDownLatch prets =
                new CountDownLatch(evenements.size());

        CountDownLatch departCommun =
                new CountDownLatch(1);

        List<Future<
                OffreCovoiturageService.ResultatTraitement
                >> futures = new ArrayList<>();

        try {

            for (TrajetEvent event : evenements) {

                futures.add(executor.submit(() -> {

                    prets.countDown();

                    attendreSignal(departCommun);

                    return transactionTemplate.execute(
                            status -> {

                                configurerDelaisPostgreSQL();

                                return service.traiterEvenement(
                                        event
                                );
                            }
                    );
                }));
            }

            attendreSignal(prets);

            departCommun.countDown();

            List<OffreCovoiturageService.ResultatTraitement>
                    resultats = new ArrayList<>();

            for (var future : futures) {

                resultats.add(
                        future.get(
                                40,
                                TimeUnit.SECONDS
                        )
                );
            }

            return resultats;

        } finally {

            departCommun.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // EXECUTION DE DEUX TRANSACTIONS CONTROLEES
    // ==========================================

    private <A, B> Resultats<A, B>
    executerDeuxTransactions(
            Supplier<A> operationA,
            Supplier<B> operationB,
            boolean blocageAttendu,
            boolean rollbackA
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch operationAEffectuee =
                new CountDownLatch(1);

        CountDownLatch libererTransactionA =
                new CountDownLatch(1);

        CompletableFuture<Integer> pidA =
                new CompletableFuture<>();

        CompletableFuture<Integer> pidB =
                new CompletableFuture<>();

        try {

            Future<A> futureA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidA.complete(lirePid());

                                A resultat =
                                        operationA.get();

                                entityManager.flush();

                                operationAEffectuee.countDown();

                                attendreSignal(
                                        libererTransactionA
                                );

                                if (rollbackA) {

                                    status.setRollbackOnly();
                                }

                                return resultat;
                            })
                    );

            attendreSignal(operationAEffectuee);

            Future<B> futureB =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidB.complete(lirePid());

                                return operationB.get();
                            })
                    );

            Integer connexionA =
                    pidA.get(5, TimeUnit.SECONDS);

            Integer connexionB =
                    pidB.get(5, TimeUnit.SECONDS);

            assertNotEquals(
                    connexionA,
                    connexionB,
                    "Deux connexions independantes requises."
            );

            B resultatB;

            if (blocageAttendu) {

                attendreBlocagePostgreSQL(
                        connexionA,
                        connexionB
                );

                assertFalse(futureA.isDone());

                assertFalse(futureB.isDone());

                libererTransactionA.countDown();

                A resultatA =
                        futureA.get(
                                15,
                                TimeUnit.SECONDS
                        );

                resultatB =
                        futureB.get(
                                15,
                                TimeUnit.SECONDS
                        );

                System.out.println(
                        "Blocage PostgreSQL observe : "
                                + connexionB
                                + " attend "
                                + connexionA
                );

                return new Resultats<>(
                        resultatA,
                        resultatB
                );

            } else {

                // B doit terminer pendant que A
                // conserve encore ses verrous.

                resultatB =
                        futureB.get(
                                10,
                                TimeUnit.SECONDS
                        );

                assertFalse(futureA.isDone());

                libererTransactionA.countDown();

                A resultatA =
                        futureA.get(
                                15,
                                TimeUnit.SECONDS
                        );

                return new Resultats<>(
                        resultatA,
                        resultatB
                );
            }

        } finally {

            libererTransactionA.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // VERIFICATION DU BLOCAGE POSTGRESQL
    // ==========================================

    private void attendreBlocagePostgreSQL(
            Integer connexionA,
            Integer connexionB
    ) throws InterruptedException {

        long limite = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(8);

        while (System.nanoTime() < limite) {

            Boolean bloque =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT ? = ANY(
                                pg_blocking_pids(?)
                            )
                            """,
                            Boolean.class,
                            connexionA,
                            connexionB
                    );

            if (Boolean.TRUE.equals(bloque)) {

                return;
            }

            Thread.sleep(50);
        }

        fail(
                "PostgreSQL n'a pas confirme "
                        + "le blocage de B par A."
        );
    }

    private void configurerDelaisPostgreSQL() {

        jdbcTemplate.execute(
                "SET LOCAL lock_timeout = '20s'"
        );

        jdbcTemplate.execute(
                "SET LOCAL statement_timeout = '25s'"
        );
    }

    private Integer lirePid() {

        return jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
        );
    }

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private TrajetEvent creation(
            Long trajetId,
            Long version
    ) {

        return evenement(
                UUID.randomUUID(),
                trajetId,
                version,
                TRAJET_CREE,
                PROGRAMME,
                5,
                new BigDecimal("25.00"),
                true,
                null
        );
    }

    private TrajetEvent evenement(
            UUID eventId,
            Long trajetId,
            Long version,
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            int places,
            BigDecimal prix,
            boolean disponible,
            String motif
    ) {

        return new TrajetEvent(
                eventId,
                type,
                trajetId,
                "Tunis",
                "Tabarka",
                depart,
                arrivee,
                places,
                prix,
                statut,
                disponible,
                motif,
                Instant.now(),
                1,
                version
        );
    }

    private OffreCovoiturage consulter(
            Long trajetId
    ) {

        return service.consulterOffre(trajetId)
                .orElseThrow();
    }

    private List<OffreCovoiturage> rechercher() {

        return service.rechercherOffres(
                "Tunis",
                "Tabarka",
                3,
                depart.minusHours(1),
                arrivee.plusHours(1),
                new BigDecimal("100.00")
        );
    }

    private void attendreSignal(
            CountDownLatch latch
    ) {

        try {

            if (!latch.await(
                    20,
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

    private void arreterExecutor(
            ExecutorService executor
    ) throws InterruptedException {

        executor.shutdownNow();

        assertTrue(
                executor.awaitTermination(
                        45,
                        TimeUnit.SECONDS
                ),
                "Les threads doivent terminer."
        );
    }

    private record Resultats<A, B>(
            A a,
            B b
    ) {
    }
}
