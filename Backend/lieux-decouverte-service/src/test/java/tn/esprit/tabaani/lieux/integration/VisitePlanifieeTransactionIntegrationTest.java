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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.IllegalTransactionStateException;

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.dto.VisitePlanifieeResponse;
import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.StatutTransport;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;
import tn.esprit.tabaani.lieux.services.VerrouTrajetService;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:postgresql://localhost:5432/tabaani_lieux_test"
        }
)
@ActiveProfiles("integration")
class VisitePlanifieeTransactionIntegrationTest {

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
            new AtomicLong(1000000L);

    private Long lieuId;
    private Long trajetId;
    private Long secondTrajetId;

    private LocalDateTime debut;
    private LocalDateTime fin;

    private long visitesAvant;
    private long annulationsAvant;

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

        trajetId = COMPTEUR_TRAJETS.incrementAndGet();

        secondTrajetId =
                COMPTEUR_TRAJETS.incrementAndGet();

        debut = LocalDateTime.of(
                2027, 7, 15, 9, 0
        );

        fin = debut.plusHours(2);

        lieuId = transactionTemplate.execute(status -> {

            Categorie categorie = new Categorie();

            categorie.setNom(
                    "Culture F7 " + UUID.randomUUID()
            );

            categorie.setDescription(
                    "Categorie de test integration F7"
            );

            entityManager.persist(categorie);

            Lieu lieu = new Lieu();

            lieu.setNom("Musee Test Integration F7");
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

        visitesAvant = compterVisites();

        annulationsAvant = compterAnnulations();
    }

    // ==========================================
    // TEST 1 - Confirmation et persistance reelle
    // ==========================================

    @Test
    void doitPersisterVisiteConfirmee() {

        VisitePlanifieeResponse resultat =
                creerVisite(Set.of(
                        trajetId,
                        secondTrajetId
                ));

        assertNotNull(resultat.id());

        assertEquals(
                StatutTransport.CONFIRME,
                resultat.statutTransport()
        );

        assertEquals(
                visitesAvant + 1,
                compterVisites()
        );

        assertEquals(
                annulationsAvant,
                compterAnnulations()
        );

        VisitePlanifieeResponse persistee =
                visiteService.consulterVisite(
                        resultat.id()
                );

        assertEquals(resultat, persistee);

        Long nombreTrajets =
                jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM visite_trajet
                        WHERE visite_id = ?
                        """,
                        Long.class,
                        resultat.id()
                );

        assertEquals(2L, nombreTrajets);
    }

    // ==========================================
    // TEST 2 - Annulation et Dirty Checking JPA
    // ==========================================

    @Test
    void doitPersisterModificationStatutTransport() {

        var visite = creerVisite(
                Set.of(trajetId)
        );

        var event = creerEvenement(trajetId);

        int nombreModifie =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(1, nombreModifie);

        assertEquals(
                annulationsAvant + 1,
                compterAnnulations()
        );

        assertEquals(
                visitesAvant + 1,
                compterVisites()
        );

        var resultat =
                visiteService.consulterVisite(
                        visite.id()
                );

        assertEquals(
                StatutTransport.A_REVOIR,
                resultat.statutTransport()
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite.id())
        );

        assertEquals(
                event.eventId(),
                jdbcTemplate.queryForObject(
                        """
                        SELECT event_id
                        FROM trajet_annule
                        WHERE trajet_id = ?
                        """,
                        String.class,
                        trajetId
                )
        );
    }

    // ==========================================
    // TEST 3 - Conservation du programme
    // ==========================================

    @Test
    void doitConserverLieuEtCreneauApresAnnulation() {

        var avant = creerVisite(
                Set.of(trajetId, secondTrajetId)
        );

        visiteService.traiterTrajetAnnule(
                creerEvenement(trajetId)
        );

        var apres =
                visiteService.consulterVisite(
                        avant.id()
                );

        assertAll(
                () -> assertEquals(
                        avant.id(), apres.id()
                ),
                () -> assertEquals(
                        avant.lieuId(), apres.lieuId()
                ),
                () -> assertEquals(
                        avant.voyageId(), apres.voyageId()
                ),
                () -> assertEquals(
                        avant.etapeId(), apres.etapeId()
                ),
                () -> assertEquals(
                        avant.dateDebut(), apres.dateDebut()
                ),
                () -> assertEquals(
                        avant.dateFin(), apres.dateFin()
                ),
                () -> assertEquals(
                        avant.trajetIds(), apres.trajetIds()
                ),
                () -> assertEquals(
                        StatutTransport.A_REVOIR,
                        apres.statutTransport()
                )
        );
    }

    // ==========================================
    // TEST 4 - Idempotence avec le meme eventId
    // ==========================================

    @Test
    void doitIgnorerEvenementDupliqueEnBase() {

        var visite = creerVisite(
                Set.of(trajetId)
        );

        var event = creerEvenement(trajetId);

        assertEquals(
                1,
                visiteService.traiterTrajetAnnule(event)
        );

        Long versionAvant = lireVersion(visite.id());

        assertEquals(
                0,
                visiteService.traiterTrajetAnnule(event)
        );

        assertEquals(
                annulationsAvant + 1,
                compterAnnulations()
        );

        assertEquals(
                1L,
                compterAnnulationsTrajet(trajetId)
        );

        assertEquals(
                versionAvant,
                lireVersion(visite.id())
        );
    }

    // ==========================================
    // TEST 5 - Meme trajet, nouvel eventId
    // ==========================================

    @Test
    void doitIgnorerNouvelleAnnulationDuMemeTrajet() {

        var premierEvent =
                creerEvenement(trajetId);

        var secondEvent =
                creerEvenement(trajetId);

        assertNotEquals(
                premierEvent.eventId(),
                secondEvent.eventId()
        );

        assertEquals(
                0,
                visiteService.traiterTrajetAnnule(
                        premierEvent
                )
        );

        assertEquals(
                0,
                visiteService.traiterTrajetAnnule(
                        secondEvent
                )
        );

        assertEquals(
                1L,
                compterAnnulationsTrajet(trajetId)
        );

        assertEquals(
                annulationsAvant + 1,
                compterAnnulations()
        );

        assertEquals(
                premierEvent.eventId(),
                jdbcTemplate.queryForObject(
                        """
                        SELECT event_id
                        FROM trajet_annule
                        WHERE trajet_id = ?
                        """,
                        String.class,
                        trajetId
                )
        );
    }

    // ==========================================
    // TEST 6 - Annulation avant confirmation
    // ==========================================

    @Test
    void doitCreerVisiteARevoirSiTrajetDejaAnnule() {

        visiteService.traiterTrajetAnnule(
                creerEvenement(trajetId)
        );

        var visite = creerVisite(
                Set.of(trajetId, secondTrajetId)
        );

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.statutTransport()
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite.id())
        );

        assertEquals(
                visitesAvant + 1,
                compterVisites()
        );
    }

    // ==========================================
    // TEST 7 - Rollback de la confirmation
    // ==========================================

    @Test
    void doitAnnulerCreationVisiteEnCasException() {

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        status -> {

                            creerVisite(
                                    Set.of(trajetId)
                            );

                            entityManager.flush();

                            assertEquals(
                                    visitesAvant + 1,
                                    compterVisites()
                            );

                            throw new IllegalStateException(
                                    "Rollback volontaire F7"
                            );
                        }
                )
        );

        assertEquals(
                visitesAvant,
                compterVisites()
        );

        assertEquals(
                annulationsAvant,
                compterAnnulations()
        );

        // Une nouvelle transaction doit pouvoir
        // reprendre le verrou du meme trajet.

        var resultat = creerVisite(
                Set.of(trajetId)
        );

        assertEquals(
                StatutTransport.CONFIRME,
                resultat.statutTransport()
        );
    }

    // ==========================================
    // TEST 8 - Rollback annulation et statut
    // ==========================================

    @Test
    void doitAnnulerEnsembleAnnulationEtModification() {

        var visite = creerVisite(
                Set.of(trajetId)
        );

        Long versionAvant = lireVersion(visite.id());

        var event = creerEvenement(trajetId);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        status -> {

                            assertEquals(
                                    1,
                                    visiteService
                                            .traiterTrajetAnnule(
                                                    event
                                            )
                            );

                            entityManager.flush();

                            assertEquals(
                                    1L,
                                    compterAnnulationsTrajet(
                                            trajetId
                                    )
                            );

                            assertEquals(
                                    "A_REVOIR",
                                    lireStatut(visite.id())
                            );

                            throw new IllegalStateException(
                                    "Rollback volontaire annulation"
                            );
                        }
                )
        );

        assertEquals(
                0L,
                compterAnnulationsTrajet(trajetId)
        );

        assertEquals(
                annulationsAvant,
                compterAnnulations()
        );

        assertEquals(
                "CONFIRME",
                lireStatut(visite.id())
        );

        assertEquals(
                versionAvant,
                lireVersion(visite.id())
        );

        // Le meme evenement doit pouvoir etre
        // retraite apres le rollback.

        assertEquals(
                1,
                visiteService.traiterTrajetAnnule(event)
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite.id())
        );
    }

    // ==========================================
    // TEST 9 - Plusieurs visites concernees
    // ==========================================

    @Test
    void doitModifierUniquementVisitesConcernees() {

        var visite1 = creerVisite(
                Set.of(trajetId)
        );

        var visite2 = creerVisite(
                Set.of(trajetId, secondTrajetId)
        );

        var visiteNonConcernee = creerVisite(
                Set.of(secondTrajetId)
        );

        assertEquals(
                2,
                visiteService.traiterTrajetAnnule(
                        creerEvenement(trajetId)
                )
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite1.id())
        );

        assertEquals(
                "A_REVOIR",
                lireStatut(visite2.id())
        );

        assertEquals(
                "CONFIRME",
                lireStatut(visiteNonConcernee.id())
        );

        assertEquals(
                visitesAvant + 3,
                compterVisites()
        );

        assertEquals(
                annulationsAvant + 1,
                compterAnnulations()
        );
    }

    // ==========================================
    // TEST 10 - Visite invalide
    // ==========================================

    @Test
    void neDoitRienPersisterSiVisiteInvalide() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> visiteService.enregistrerVisite(
                                lieuId,
                                10L,
                                20L,
                                fin,
                                debut,
                                Set.of(trajetId)
                        )
                );

        assertEquals(
                400,
                exception.getStatusCode().value()
        );

        assertEquals(
                visitesAvant,
                compterVisites()
        );

        assertEquals(
                annulationsAvant,
                compterAnnulations()
        );
    }

    // ==========================================
    // TEST 11 - Verrou hors transaction interdit
    // ==========================================

    @Test
    void doitRefuserVerrouillageHorsTransaction() {

        assertThrows(
                IllegalTransactionStateException.class,
                () -> verrouTrajetService
                        .verrouillerTrajet(trajetId)
        );
    }

    // ==========================================
    // TEST 12 - Verrou transactionnel PostgreSQL
    // ==========================================

    @Test
    void doitAcquerirVerrouDansTransaction() {

        transactionTemplate.executeWithoutResult(
                status -> {

                    verrouTrajetService.verrouillerTrajet(
                            trajetId
                    );

                    Long nombreVerrous =
                            jdbcTemplate.queryForObject(
                                    """
                                    SELECT COUNT(*)
                                    FROM pg_locks
                                    WHERE locktype = 'advisory'
                                      AND pid = pg_backend_pid()
                                      AND granted = true
                                    """,
                                    Long.class
                            );

                    assertTrue(nombreVerrous >= 1);
                }
        );

        transactionTemplate.executeWithoutResult(
                status -> {

                    Boolean verrouDisponible =
                            jdbcTemplate.queryForObject(
                                    """
                                    SELECT pg_try_advisory_xact_lock(?)
                                    """,
                                    Boolean.class,
                                    -trajetId
                            );

                    assertEquals(
                            Boolean.TRUE,
                            verrouDisponible
                    );
                }
        );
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
            Long idTrajet
    ) {

        return new TrajetAnnuleEvent(
                UUID.randomUUID().toString(),
                "TRAJET_ANNULE",
                idTrajet,
                "Test integration PostgreSQL F7",
                LocalDateTime.now()
        );
    }

    private long compterVisites() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM visite_planifiee",
                Long.class
        );
    }

    private long compterAnnulations() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM trajet_annule",
                Long.class
        );
    }

    private long compterAnnulationsTrajet(
            Long idTrajet
    ) {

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
}