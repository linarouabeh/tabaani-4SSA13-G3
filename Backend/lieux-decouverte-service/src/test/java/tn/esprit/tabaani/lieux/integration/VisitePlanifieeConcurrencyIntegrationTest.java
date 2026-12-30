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
import tn.esprit.tabaani.lieux.services.VerrouTrajetService;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/tabaani_lieux_test"
        }
)
@ActiveProfiles("integration")
class VisitePlanifieeConcurrencyIntegrationTest {

    @Autowired
    private VisitePlanifieeService visiteService;

    @Autowired
    private VerrouTrajetService verrouTrajetService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private static final AtomicLong COMPTEUR_TRAJETS =
            new AtomicLong(2000000L);

    private Long lieuId;
    private Long trajetId;
    private Long secondTrajetId;

    private LocalDateTime debut;
    private LocalDateTime fin;

    @BeforeEach
    void preparerDonnees() {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "tabaani_lieux_test",
                database,
                "Utiliser uniquement la base de test."
        );

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setTimeout(30);

        trajetId = COMPTEUR_TRAJETS.incrementAndGet();

        secondTrajetId =
                COMPTEUR_TRAJETS.incrementAndGet();

        debut = LocalDateTime.of(
                2027, 8, 15, 9, 0
        );

        fin = debut.plusHours(2);

        lieuId = transactionTemplate.execute(status -> {

            Categorie categorie = new Categorie();

            categorie.setNom(
                    "Culture F7 Concurrence "
                            + UUID.randomUUID()
            );

            categorie.setDescription(
                    "Categorie de test F7"
            );

            entityManager.persist(categorie);

            Lieu lieu = new Lieu();

            lieu.setNom("Musee Test Concurrence F7");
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
    // TEST 1 - Exclusion mutuelle
    // ==========================================

    @Test
    void doitBloquerVerrouConcurrentSurMemeTrajet()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch verrouAcquis =
                new CountDownLatch(1);

        CountDownLatch libererTransaction =
                new CountDownLatch(1);

        try {

            Future<Integer> transactionA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                verrouTrajetService
                                        .verrouillerTrajet(trajetId);

                                Integer pid = lirePid();

                                verrouAcquis.countDown();

                                attendreSignal(libererTransaction);

                                return pid;
                            })
                    );

            attendreSignal(verrouAcquis);

            Future<Boolean> transactionB =
                    executor.submit(() ->
                            transactionTemplate.execute(status ->
                                    essayerVerrou(trajetId)
                            )
                    );

            assertEquals(
                    Boolean.FALSE,
                    transactionB.get(10, TimeUnit.SECONDS),
                    "B ne doit pas obtenir le verrou détenu par A."
            );

            assertFalse(transactionA.isDone());

            libererTransaction.countDown();

            transactionA.get(10, TimeUnit.SECONDS);

            assertEquals(
                    Boolean.TRUE,
                    transactionTemplate.execute(status ->
                            essayerVerrou(trajetId)
                    )
            );

            System.out.println(
                    "F7 TEST 1 : exclusion mutuelle validee."
            );

        } finally {

            libererTransaction.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // TEST 2 - Trajets independants
    // ==========================================

    @Test
    void doitAutoriserVerrousSurTrajetsDifferents()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch verrouAcquis =
                new CountDownLatch(1);

        CountDownLatch libererTransaction =
                new CountDownLatch(1);

        try {

            Future<Integer> transactionA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                verrouTrajetService
                                        .verrouillerTrajet(trajetId);

                                Integer pid = lirePid();

                                verrouAcquis.countDown();

                                attendreSignal(libererTransaction);

                                return pid;
                            })
                    );

            attendreSignal(verrouAcquis);

            Future<Boolean> transactionB =
                    executor.submit(() ->
                            transactionTemplate.execute(status ->
                                    essayerVerrou(secondTrajetId)
                            )
                    );

            assertEquals(
                    Boolean.TRUE,
                    transactionB.get(10, TimeUnit.SECONDS)
            );

            assertFalse(transactionA.isDone());

            libererTransaction.countDown();

            transactionA.get(10, TimeUnit.SECONDS);

            System.out.println(
                    "F7 TEST 2 : trajets independants valides."
            );

        } finally {

            libererTransaction.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // TEST 3 - Deux annulations du meme trajet
    // avec deux eventId differents
    // ==========================================

    @Test
    void doitIgnorerAnnulationsConcurrentesMemeTrajet()
            throws Exception {

        var visite = creerVisite(
                Set.of(trajetId)
        );

        var eventA = creerEvenement(trajetId);

        var eventB = creerEvenement(trajetId);

        Resultats<Integer, Integer> resultats =
                executerTransactionsConcurrentes(
                        () -> visiteService
                                .traiterTrajetAnnule(eventA),

                        () -> visiteService
                                .traiterTrajetAnnule(eventB)
                );

        assertEquals(1, resultats.a());
        assertEquals(0, resultats.b());

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite.id())
        );

        assertEquals(
                eventA.eventId(),
                lireEventId(trajetId)
        );

        System.out.println(
                "F7 TEST 3 : une seule annulation enregistree."
        );
    }

    // ==========================================
    // TEST 4 - Deux trajets differents annules
    // pour une meme visite
    // ==========================================

    @Test
    void doitGererAnnulationsConcurrentesMemeVisite()
            throws Exception {

        var visite = creerVisite(
                Set.of(trajetId, secondTrajetId)
        );

        Long versionAvant =
                lireVersion(visite.id());

        var eventA = creerEvenement(trajetId);

        var eventB = creerEvenement(secondTrajetId);

        Resultats<Integer, Integer> resultats =
                executerTransactionsConcurrentes(
                        () -> visiteService
                                .traiterTrajetAnnule(eventA),

                        () -> visiteService
                                .traiterTrajetAnnule(eventB)
                );

        assertEquals(
                1,
                resultats.a() + resultats.b()
        );

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        assertEquals(
                1L,
                compterAnnulations(secondTrajetId)
        );

        var resultat =
                visiteService.consulterVisite(visite.id());

        assertEquals(
                StatutTransport.A_REVOIR,
                resultat.statutTransport()
        );

        assertEquals(
                visite.lieuId(),
                resultat.lieuId()
        );

        assertEquals(
                visite.dateDebut(),
                resultat.dateDebut()
        );

        assertEquals(
                visite.dateFin(),
                resultat.dateFin()
        );

        assertEquals(
                visite.trajetIds(),
                resultat.trajetIds()
        );

        assertEquals(
                versionAvant + 1,
                lireVersion(visite.id())
        );

        System.out.println(
                "F7 TEST 4 : deux annulations, "
                        + "une seule modification de visite."
        );
    }

    // ==========================================
    // TEST 5 - Annulation avant confirmation
    // avec transactions simultanees
    // ==========================================

    @Test
    void doitGererConfirmationPendantAnnulation()
            throws Exception {

        var event = creerEvenement(trajetId);

        Resultats<Integer, VisitePlanifieeResponse>
                resultats =
                executerTransactionsConcurrentes(
                        () -> visiteService
                                .traiterTrajetAnnule(event),

                        () -> creerVisite(
                                Set.of(trajetId, secondTrajetId)
                        )
                );

        assertEquals(0, resultats.a());

        assertEquals(
                StatutTransport.A_REVOIR,
                resultats.b().statutTransport()
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(resultats.b().id())
        );

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        System.out.println(
                "F7 TEST 5 : confirmation apres annulation "
                        + "correctement marquee A_REVOIR."
        );
    }

    // ==========================================
    // TEST 6 - Confirmation avant annulation
    // avec transactions simultanees
    // ==========================================

    @Test
    void doitGererAnnulationPendantConfirmation()
            throws Exception {

        var event = creerEvenement(trajetId);

        Resultats<VisitePlanifieeResponse, Integer>
                resultats =
                executerTransactionsConcurrentes(
                        () -> creerVisite(
                                Set.of(trajetId, secondTrajetId)
                        ),

                        () -> visiteService
                                .traiterTrajetAnnule(event)
                );

        assertEquals(
                StatutTransport.CONFIRME,
                resultats.a().statutTransport()
        );

        assertEquals(1, resultats.b());

        var visiteFinale =
                visiteService.consulterVisite(
                        resultats.a().id()
                );

        assertEquals(
                StatutTransport.A_REVOIR,
                visiteFinale.statutTransport()
        );

        assertEquals(
                resultats.a().lieuId(),
                visiteFinale.lieuId()
        );

        assertEquals(
                debut,
                visiteFinale.dateDebut()
        );

        assertEquals(
                fin,
                visiteFinale.dateFin()
        );

        assertEquals(
                Set.of(trajetId, secondTrajetId),
                visiteFinale.trajetIds()
        );

        System.out.println(
                "F7 TEST 6 : visite confirmee puis "
                        + "correctement marquee A_REVOIR."
        );
    }

    // ==========================================
    // TEST 7 - Meme evenement recu simultanement
    // ==========================================

    @Test
    void doitGarantirIdempotenceConcurrente()
            throws Exception {

        var visite = creerVisite(
                Set.of(trajetId)
        );

        var event = creerEvenement(trajetId);

        Resultats<Integer, Integer> resultats =
                executerTransactionsConcurrentes(
                        () -> visiteService
                                .traiterTrajetAnnule(event),

                        () -> visiteService
                                .traiterTrajetAnnule(event)
                );

        assertEquals(1, resultats.a());
        assertEquals(0, resultats.b());

        assertEquals(
                1L,
                compterAnnulations(trajetId)
        );

        Long nombreEvenements =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM trajet_annule
                        WHERE event_id = ?
                        """,
                        Long.class,
                        event.eventId()
                );

        assertEquals(1L, nombreEvenements);

        assertEquals(
                "A_REVOIR",
                lireStatut(visite.id())
        );

        System.out.println(
                "F7 TEST 7 : idempotence concurrente validee."
        );
    }

    // ==========================================
    // TEST 8 - Liberation apres rollback
    // ==========================================

    @Test
    void doitLibererVerrouApresRollback()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch verrouAcquis =
                new CountDownLatch(1);

        CountDownLatch autoriserRollback =
                new CountDownLatch(1);

        try {

            Future<?> transactionA =
                    executor.submit(() ->
                            transactionTemplate
                                    .executeWithoutResult(status -> {

                                        verrouTrajetService
                                                .verrouillerTrajet(
                                                        trajetId
                                                );

                                        verrouAcquis.countDown();

                                        attendreSignal(
                                                autoriserRollback
                                        );

                                        status.setRollbackOnly();
                                    })
                    );

            attendreSignal(verrouAcquis);

            Future<Boolean> transactionB =
                    executor.submit(() ->
                            transactionTemplate.execute(status ->
                                    essayerVerrou(trajetId)
                            )
                    );

            assertEquals(
                    Boolean.FALSE,
                    transactionB.get(10, TimeUnit.SECONDS)
            );

            autoriserRollback.countDown();

            transactionA.get(10, TimeUnit.SECONDS);

            Future<Boolean> transactionC =
                    executor.submit(() ->
                            transactionTemplate.execute(status ->
                                    essayerVerrou(trajetId)
                            )
                    );

            assertEquals(
                    Boolean.TRUE,
                    transactionC.get(10, TimeUnit.SECONDS)
            );

            System.out.println(
                    "F7 TEST 8 : verrou libere apres rollback."
            );

        } finally {

            autoriserRollback.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // EXECUTION DE DEUX TRANSACTIONS CONCURRENTES
    // ==========================================

    private <A, B> Resultats<A, B>
    executerTransactionsConcurrentes(
            Supplier<A> operationA,
            Supplier<B> operationB
    ) throws Exception {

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

            Future<A> futureA =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidA.complete(lirePid());

                                A resultat = operationA.get();

                                entityManager.flush();

                                operationAEffectuee.countDown();

                                attendreSignal(
                                        libererTransactionA
                                );

                                return resultat;
                            })
                    );

            attendreSignal(operationAEffectuee);

            Future<B> futureB =
                    executor.submit(() ->
                            transactionTemplate.execute(status -> {

                                configurerDelaisPostgreSQL();

                                pidB.complete(lirePid());

                                transactionBDemarree.countDown();

                                return operationB.get();
                            })
                    );

            attendreSignal(transactionBDemarree);

            Integer connexionA =
                    pidA.get(5, TimeUnit.SECONDS);

            Integer connexionB =
                    pidB.get(5, TimeUnit.SECONDS);

            assertNotEquals(
                    connexionA,
                    connexionB,
                    "Les transactions doivent utiliser "
                            + "deux connexions independantes."
            );

            attendreBlocagePostgreSQL(
                    connexionA,
                    connexionB
            );

            assertFalse(
                    futureA.isDone(),
                    "A doit conserver ses verrous."
            );

            assertFalse(
                    futureB.isDone(),
                    "B doit attendre la liberation des verrous."
            );

            libererTransactionA.countDown();

            A resultatA =
                    futureA.get(15, TimeUnit.SECONDS);

            B resultatB =
                    futureB.get(15, TimeUnit.SECONDS);

            System.out.println(
                    "Connexion PostgreSQL A : " + connexionA
            );

            System.out.println(
                    "Connexion PostgreSQL B : " + connexionB
            );

            System.out.println(
                    "Blocage concurrent observe puis libere."
            );

            return new Resultats<>(
                    resultatA,
                    resultatB
            );

        } finally {

            libererTransactionA.countDown();

            arreterExecutor(executor);
        }
    }

    // ==========================================
    // VERIFIER LE BLOCAGE REEL DANS POSTGRESQL
    // ==========================================

    private void attendreBlocagePostgreSQL(
            Integer connexionA,
            Integer connexionB
    ) throws InterruptedException {

        long limite = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(8);

        while (System.nanoTime() < limite) {

            Boolean bloque = jdbcTemplate.queryForObject(
                    """
                    SELECT ? = ANY(pg_blocking_pids(?))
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

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private Integer lirePid() {

        return jdbcTemplate.queryForObject(
                "SELECT pg_backend_pid()",
                Integer.class
        );
    }

    private Boolean essayerVerrou(Long idTrajet) {

        return jdbcTemplate.queryForObject(
                "SELECT pg_try_advisory_xact_lock(?)",
                Boolean.class,
                -idTrajet
        );
    }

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
            Long idTrajet
    ) {

        return new TrajetAnnuleEvent(
                UUID.randomUUID().toString(),
                "TRAJET_ANNULE",
                idTrajet,
                "Test concurrence PostgreSQL F7",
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

    private String lireStatut(Long visiteId) {

        return jdbcTemplate.queryForObject(
                """
                SELECT statut_transport
                FROM visite_planifiee
                WHERE id = ?
                """,
                String.class,
                visiteId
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

    private void attendreSignal(CountDownLatch latch) {

        try {

            if (!latch.await(20, TimeUnit.SECONDS)) {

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
                        35,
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