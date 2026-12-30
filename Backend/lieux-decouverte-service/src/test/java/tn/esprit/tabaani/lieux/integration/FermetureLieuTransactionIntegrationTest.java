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

import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.services.FermetureLieuService;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE
)
@ActiveProfiles("integration")
class FermetureLieuTransactionIntegrationTest {

    @Autowired
    private FermetureLieuService fermetureLieuService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private Long lieuId;

    private long fermeturesAvant;

    private long evenementsAvant;

    @BeforeEach
    void preparerDonnees() {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "tabaani_lieux_test",
                database,
                "Les tests doivent utiliser la base dédiée."
        );

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        lieuId = transactionTemplate.execute(status -> {

            Categorie categorie = new Categorie();
            categorie.setNom("Culture - Test integration");
            categorie.setDescription("Categorie de test F6");

            entityManager.persist(categorie);

            Lieu lieu = new Lieu();
            lieu.setNom("Musee Test Integration F6");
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

        fermeturesAvant = compterFermetures();
        evenementsAvant = compterEvenements();
    }

    // ==========================================
    // TEST 1 : COMMIT REUSSI
    // ==========================================

    @Test
    void doitEnregistrerFermetureEtEvenementEnsemble() {

        var resultat = fermetureLieuService.ajouterFermeture(
                lieuId,
                demandeValide()
        );

        assertNotNull(resultat);
        assertNotNull(resultat.id());

        assertEquals(
                fermeturesAvant + 1,
                compterFermetures()
        );

        assertEquals(
                evenementsAvant + 1,
                compterEvenements()
        );

        Long nombreEvenements = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM outbox_event
                WHERE type_evenement =
                      'LIEU_FERME_TEMPORAIREMENT'
                  AND routing_key = 'lieuFermeQueue'
                  AND published_at IS NULL
                  AND CAST(payload AS jsonb)
                      ->> 'fermetureId' = ?
                """,
                Long.class,
                resultat.id().toString()
        );

        assertEquals(1L, nombreEvenements);
    }

    // ==========================================
    // TEST 2 : ROLLBACK APRES LES INSERTIONS
    // ==========================================

    @Test
    void doitAnnulerLesDeuxInsertionsEnCasException() {

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        status -> {

                            fermetureLieuService.ajouterFermeture(
                                    lieuId,
                                    demandeValide()
                            );

                            entityManager.flush();

                            assertEquals(
                                    fermeturesAvant + 1,
                                    compterFermetures()
                            );

                            assertEquals(
                                    evenementsAvant + 1,
                                    compterEvenements()
                            );

                            throw new IllegalStateException(
                                    "Erreur volontaire apres insertion"
                            );
                        }
                )
        );

        assertEquals(
                fermeturesAvant,
                compterFermetures()
        );

        assertEquals(
                evenementsAvant,
                compterEvenements()
        );
    }

    // ==========================================
    // TEST 3 : ECHEC INSERTION OUTBOX
    // ==========================================

    @Test
    void doitAnnulerFermetureSiOutboxEchoue() {

        try {

            jdbcTemplate.execute(
                    """
                    ALTER TABLE outbox_event
                    ADD CONSTRAINT test_refus_outbox
                    CHECK (
                        type_evenement <>
                        'LIEU_FERME_TEMPORAIREMENT'
                    ) NOT VALID
                    """
            );

            assertThrows(
                    RuntimeException.class,
                    () -> fermetureLieuService.ajouterFermeture(
                            lieuId,
                            demandeValide()
                    )
            );

            assertEquals(
                    fermeturesAvant,
                    compterFermetures()
            );

            assertEquals(
                    evenementsAvant,
                    compterEvenements()
            );

        } finally {

            jdbcTemplate.execute(
                    """
                    ALTER TABLE outbox_event
                    DROP CONSTRAINT IF EXISTS test_refus_outbox
                    """
            );
        }
    }

    // ==========================================
    // TEST 4 : FERMETURE INVALIDE
    // ==========================================

    @Test
    void neDoitRienEnregistrerSiFermetureInvalide() {

        var demande = new FermetureLieuService.Demande(
                LocalDateTime.of(2027, 6, 15, 18, 0),
                LocalDateTime.of(2027, 6, 15, 8, 0),
                "Dates invalides"
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> fermetureLieuService.ajouterFermeture(
                        lieuId,
                        demande
                )
        );

        assertEquals(
                400,
                exception.getStatusCode().value()
        );

        assertEquals(
                fermeturesAvant,
                compterFermetures()
        );

        assertEquals(
                evenementsAvant,
                compterEvenements()
        );
    }

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private FermetureLieuService.Demande demandeValide() {

        return new FermetureLieuService.Demande(
                LocalDateTime.of(2027, 6, 15, 8, 0),
                LocalDateTime.of(2027, 6, 15, 18, 0),
                "TEST F6 - Atomicite PostgreSQL"
        );
    }

    private long compterFermetures() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fermeture_lieu",
                Long.class
        );
    }

    private long compterEvenements() {

        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_event",
                Long.class
        );
    }
}