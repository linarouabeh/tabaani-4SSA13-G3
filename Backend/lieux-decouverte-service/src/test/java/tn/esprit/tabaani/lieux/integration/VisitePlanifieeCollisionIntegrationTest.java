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

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.dto.VisitePlanifieeResponse;
import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.StatutTransport;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/tabaani_lieux_test"
        }
)
@ActiveProfiles("integration")
class VisitePlanifieeCollisionIntegrationTest {

    @Autowired
    private VisitePlanifieeService visiteService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private static final AtomicLong COMPTEUR_TRAJETS =
            new AtomicLong(3000000L);

    private Long lieuId;
    private Long trajetId;
    private Long secondTrajetId;

    private LocalDateTime debut;
    private LocalDateTime fin;

    @BeforeEach
    void preparerDonnees() {

        assertEquals(
                "tabaani_lieux_test",
                jdbcTemplate.queryForObject(
                        "SELECT current_database()",
                        String.class
                )
        );

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setTimeout(30);

        trajetId = COMPTEUR_TRAJETS.incrementAndGet();

        secondTrajetId =
                COMPTEUR_TRAJETS.incrementAndGet();

        debut = LocalDateTime.of(
                2027, 9, 15, 9, 0
        );

        fin = debut.plusHours(2);

        lieuId = transactionTemplate.execute(status -> {

            Categorie categorie = new Categorie();

            categorie.setNom(
                    "Culture F7 Collision "
                            + UUID.randomUUID()
            );

            categorie.setDescription(
                    "Categorie reservee aux tests"
            );

            entityManager.persist(categorie);

            Lieu lieu = new Lieu();

            lieu.setNom("Musee Test Collision F7");
            lieu.setDescription("Lieu reserve aux tests");
            lieu.setAdresse("Tunis");
            lieu.setLatitude(36.8065);
            lieu.setLongitude(10.1815);
            lieu.setCategorie(categorie);

            entityManager.persist(lieu);
            entityManager.flush();

            return lieu.getId();
        });

        assertNotNull(lieuId);
    }

    // ==========================================
    // TEST 1 - Conservation de l'annulation
    // originale lors d'un doublon
    // ==========================================

    @Test
    void doitIgnorerDoublonSansModifierAnnulationOriginale() {

        var visite = creerVisite(Set.of(trajetId));

        String eventId = UUID.randomUUID().toString();

        var eventOriginal = creerEvenement(
                eventId,
                trajetId,
                "Motif original"
        );

        var doublon = creerEvenement(
                eventId,
                trajetId,
                "Motif modifie"
        );

        assertEquals(
                1,
                visiteService.traiterTrajetAnnule(
                        eventOriginal
                )
        );

        Long versionAvant = lireVersion(visite.id());

        assertEquals(
                0,
                visiteService.traiterTrajetAnnule(doublon)
        );

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        assertEquals(
                eventId,
                lireEventId(trajetId)
        );

        assertEquals(
                "Motif original",
                jdbcTemplate.queryForObject(
                        """
                        SELECT motif
                        FROM trajet_annule
                        WHERE trajet_id = ?
                        """,
                        String.class,
                        trajetId
                )
        );

        assertEquals(
                versionAvant,
                lireVersion(visite.id())
        );

        assertEquals(
                StatutTransport.A_REVOIR,
                visiteService.consulterVisite(
                        visite.id()
                ).statutTransport()
        );

        System.out.println(
                "F7 COLLISION TEST 1 : "
                        + "annulation originale conservee."
        );
    }

    // ==========================================
    // TEST 2 - Meme EventId, trajet different
    // ==========================================

    @Test
    void doitRefuserCollisionEventIdEnBase() {

        String eventId = UUID.randomUUID().toString();

        var eventOriginal = creerEvenement(
                eventId,
                trajetId,
                "Premiere annulation"
        );

        var collision = creerEvenement(
                eventId,
                secondTrajetId,
                "Collision EventId"
        );

        assertEquals(
                0,
                visiteService.traiterTrajetAnnule(
                        eventOriginal
                )
        );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> visiteService
                                .traiterTrajetAnnule(
                                        collision
                                )
                );

        assertTrue(
                exception.getMessage()
                        .contains("Collision EventId")
        );

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        assertEquals(
                0L,
                compterAnnulations(secondTrajetId)
        );

        assertEquals(
                eventId,
                lireEventId(trajetId)
        );

        assertEquals(
                1L,
                compterEvenements(eventId)
        );

        System.out.println(
                "F7 COLLISION TEST 2 : "
                        + "collision rejetee en base."
        );
    }

    // ==========================================
    // TEST 3 - Conservation de la visite
    // lors d'une collision EventId
    // ==========================================

    @Test
    void doitPreserverVisiteLorsCollisionEventId() {

        var visiteOriginale =
                creerVisite(Set.of(trajetId));

        var visiteNonConcernee =
                creerVisite(Set.of(secondTrajetId));

        String eventId = UUID.randomUUID().toString();

        var eventOriginal = creerEvenement(
                eventId,
                trajetId,
                "Annulation valide"
        );

        var collision = creerEvenement(
                eventId,
                secondTrajetId,
                "Annulation incoherente"
        );

        assertEquals(
                1,
                visiteService.traiterTrajetAnnule(
                        eventOriginal
                )
        );

        Long versionAvant =
                lireVersion(visiteNonConcernee.id());

        assertThrows(
                IllegalArgumentException.class,
                () -> visiteService
                        .traiterTrajetAnnule(collision)
        );

        var visiteApresCollision =
                visiteService.consulterVisite(
                        visiteNonConcernee.id()
                );

        assertEquals(
                visiteNonConcernee,
                visiteApresCollision
        );

        assertEquals(
                StatutTransport.CONFIRME,
                visiteApresCollision.statutTransport()
        );

        assertEquals(
                versionAvant,
                lireVersion(visiteNonConcernee.id())
        );

        assertEquals(
                StatutTransport.A_REVOIR,
                visiteService.consulterVisite(
                        visiteOriginale.id()
                ).statutTransport()
        );

        assertEquals(
                0L,
                compterAnnulations(secondTrajetId)
        );

        System.out.println(
                "F7 COLLISION TEST 3 : "
                        + "programme de visite preserve."
        );
    }

    // ==========================================
    // TEST 4 - Collision concurrente
    // entre deux transactions PostgreSQL
    // ==========================================

    @Test
    void doitRefuserCollisionEventIdConcurrente()
            throws Exception {

        var visiteA =
                creerVisite(Set.of(trajetId));

        var visiteB =
                creerVisite(Set.of(secondTrajetId));

        Long versionBAvant =
                lireVersion(visiteB.id());

        String eventId = UUID.randomUUID().toString();

        var eventA = creerEvenement(
                eventId,
                trajetId,
                "Annulation transaction A"
        );

        var eventB = creerEvenement(
                eventId,
                secondTrajetId,
                "Collision transaction B"
        );

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch operationAEffectuee =
                new CountDownLatch(1);

        CountDownLatch transactionBDemarree =
                new CountDownLatch(1);

        CountDownLatch libererTransactionA =
                new CountDownLatch(1);

        CompletableFuture<Integer> pidA =
                new CompletableFuture<>();

        CompletableFuture<Integer> pidB =
                new CompletableFuture<>();

        try {

            // Transaction A : enregistrer l'annulation
            // et conserver les verrous avant le commit.

            Future<Integer> futureA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidA.complete(lirePid());

                                int resultat =
                                        visiteService
                                                .traiterTrajetAnnule(
                                                        eventA
                                                );

                                entityManager.flush();

                                operationAEffectuee.countDown();

                                attendreSignal(
                                        libererTransactionA
                                );

                                return resultat;
                            })
                    );

            attendreSignal(operationAEffectuee);

            // Transaction B : meme EventId,
            // mais un autre trajet.

            Future<Integer> futureB =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidB.complete(lirePid());

                                transactionBDemarree.countDown();

                                return visiteService
                                        .traiterTrajetAnnule(
                                                eventB
                                        );
                            })
                    );

            attendreSignal(transactionBDemarree);

            Integer connexionA =
                    pidA.get(5, TimeUnit.SECONDS);

            Integer connexionB =
                    pidB.get(5, TimeUnit.SECONDS);

            assertNotEquals(
                    connexionA,
                    connexionB
            );

            // Verifier le blocage reel de B par A.

            attendreBlocagePostgreSQL(
                    connexionA,
                    connexionB
            );

            assertFalse(futureA.isDone());
            assertFalse(futureB.isDone());

            // Autoriser le commit de A.

            libererTransactionA.countDown();

            assertEquals(
                    1,
                    futureA.get(
                            15,
                            TimeUnit.SECONDS
                    )
            );

            // B doit reprendre puis rejeter la collision.

            ExecutionException exception =
                    assertThrows(
                            ExecutionException.class,
                            () -> futureB.get(
                                    15,
                                    TimeUnit.SECONDS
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

            // Une seule annulation doit etre persistee.

            assertEquals(
                    1L,
                    compterAnnulations(trajetId)
            );

            assertEquals(
                    0L,
                    compterAnnulations(secondTrajetId)
            );

            assertEquals(
                    1L,
                    compterEvenements(eventId)
            );

            assertEquals(
                    eventId,
                    lireEventId(trajetId)
            );

            // La visite A doit etre A_REVOIR.

            assertEquals(
                    StatutTransport.A_REVOIR,
                    visiteService.consulterVisite(
                            visiteA.id()
                    ).statutTransport()
            );

            // La visite B doit rester intacte.

            assertEquals(
                    visiteB,
                    visiteService.consulterVisite(
                            visiteB.id()
                    )
            );

            assertEquals(
                    versionBAvant,
                    lireVersion(visiteB.id())
            );

            System.out.println(
                    "Connexion PostgreSQL A : "
                            + connexionA
            );

            System.out.println(
                    "Connexion PostgreSQL B : "
                            + connexionB
            );

            System.out.println(
                    "F7 COLLISION TEST 4 : "
                            + "blocage concurrent observe."
            );

            System.out.println(
                    "F7 COLLISION TEST 4 : "
                            + "une seule annulation persistee."
            );

        } finally {

            libererTransactionA.countDown();

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(
                            35,
                            TimeUnit.SECONDS
                    )
            );
        }
    }

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private VisitePlanifieeResponse creerVisite(
            Set<Long> trajets
    ) {

        return visiteService.enregistrerVisite(
                lieuId,
                10L,
                20L,
                debut,
                fin,
                trajets
        );
    }

    private TrajetAnnuleEvent creerEvenement(
            String eventId,
            Long idTrajet,
            String motif
    ) {

        return new TrajetAnnuleEvent(
                eventId,
                "TRAJET_ANNULE",
                idTrajet,
                motif,
                LocalDateTime.now()
        );
    }

    private long compterAnnulations(Long idTrajet) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM trajet_annule
                WHERE trajet_id = ?
                """,
                Long.class,
                idTrajet
        );
    }

    private long compterEvenements(String eventId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM trajet_annule
                WHERE event_id = ?
                """,
                Long.class,
                eventId
        );
    }

    private String lireEventId(Long idTrajet) {

        return jdbcTemplate.queryForObject(
                """
                SELECT event_id
                FROM trajet_annule
                WHERE trajet_id = ?
                """,
                String.class,
                idTrajet
        );
    }

    private Long lireVersion(Long visiteId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT version
                FROM visite_planifiee
                WHERE id = ?
                """,
                Long.class,
                visiteId
        );
    }

    private Integer lirePid() {

        return jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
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

    private void attendreSignal(CountDownLatch latch) {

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
}