
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;
import tn.esprit.tabaani.lieux.repositories.OffreCovoiturageRepository;
import tn.esprit.tabaani.lieux.repositories.EvenementTrajetTraiteRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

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
class OffreCovoiturageIntegrationTest {

    @Autowired
    private OffreCovoiturageService service;

    @Autowired
    private OffreCovoiturageRepository offreRepository;

    @Autowired
    private EvenementTrajetTraiteRepository evenementRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TransactionTemplate transactionTemplate;

    private LocalDateTime depart;
    private LocalDateTime arrivee;
    private LocalDateTime departMin;
    private LocalDateTime arriveeMax;

    private static final BigDecimal BUDGET =
            new BigDecimal("100.00");

    @BeforeEach
    void initialiser() {

        String base = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "tabaani_lieux_test",
                base,
                "Les tests doivent utiliser la base dediee."
        );

        evenementRepository.deleteAllInBatch();
        offreRepository.deleteAllInBatch();

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        depart = LocalDateTime
                .now(ZoneId.of("Africa/Tunis"))
                .plusDays(30)
                .withHour(8)
                .withMinute(0)
                .withSecond(0)
                .withNano(0);

        arrivee = depart.plusHours(3);

        departMin = depart.minusHours(1);

        arriveeMax = arrivee.plusHours(1);
    }

    // ==========================================
    // Methodes utilitaires
    // ==========================================

    private TrajetEvent evenement(
            UUID eventId,
            Long trajetId,
            Long version,
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            String villeDepart,
            String villeDestination,
            LocalDateTime dateDepart,
            LocalDateTime dateArrivee,
            int places,
            String prix,
            boolean disponible,
            String motif
    ) {

        return new TrajetEvent(
                eventId,
                type,
                trajetId,
                villeDepart,
                villeDestination,
                dateDepart,
                dateArrivee,
                places,
                new BigDecimal(prix),
                statut,
                disponible,
                motif,
                Instant.now(),
                1,
                version
        );
    }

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
                "Tunis",
                "Tabarka",
                depart,
                arrivee,
                5,
                "25.00",
                true,
                null
        );
    }

    private TrajetEvent changement(
            Long trajetId,
            Long version,
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            int places,
            String prix,
            boolean disponible,
            String motif
    ) {

        return evenement(
                UUID.randomUUID(),
                trajetId,
                version,
                type,
                statut,
                "Tunis",
                "Tabarka",
                depart,
                arrivee,
                places,
                prix,
                disponible,
                motif
        );
    }

    private void ajouterOffre(
            Long trajetId,
            String villeDepart,
            String villeDestination,
            LocalDateTime dateDepart,
            LocalDateTime dateArrivee,
            int places,
            String prix
    ) {

        service.traiterEvenement(evenement(
                UUID.randomUUID(),
                trajetId,
                100L,
                TRAJET_CREE,
                PROGRAMME,
                villeDepart,
                villeDestination,
                dateDepart,
                dateArrivee,
                places,
                prix,
                true,
                null
        ));
    }

    private OffreCovoiturage consulter(Long trajetId) {

        return service.consulterOffre(trajetId)
                .orElseThrow();
    }

    private List<OffreCovoiturage> rechercher() {

        return rechercher(BUDGET);
    }

    private List<OffreCovoiturage> rechercher(
            BigDecimal budget
    ) {

        return service.rechercherOffres(
                "Tunis",
                "Tabarka",
                3,
                departMin,
                arriveeMax,
                budget
        );
    }

    private List<Long> ids(
            List<OffreCovoiturage> offres
    ) {

        return offres.stream()
                .map(OffreCovoiturage::getTrajetId)
                .toList();
    }

    // ==========================================
    // Persistance PostgreSQL
    // ==========================================

    @Test
    void creationPersisteOffreEtHistorique() {

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());

        OffreCovoiturage offre = consulter(42L);

        assertEquals(42L, offre.getTrajetId());

        assertEquals(127L, offre.getDerniereVersion());

        assertEquals("Tunis", offre.getDepart());

        assertEquals("Tabarka", offre.getDestination());

        assertEquals(5, offre.getPlacesDisponibles());

        assertTrue(offre.isOffreDisponible());

        assertTrue(
                evenementRepository.findById(event.eventId())
                        .orElseThrow()
                        .isApplique()
        );
    }

    @Test
    void modificationPersisteNouvelEtat() {

        service.traiterEvenement(creation(42L, 127L));

        service.traiterEvenement(changement(
                42L, 128L,
                TRAJET_MODIFIE, PROGRAMME,
                3, "30.00", true, null
        ));

        OffreCovoiturage offre = consulter(42L);

        assertEquals(128L, offre.getDerniereVersion());

        assertEquals(3, offre.getPlacesDisponibles());

        assertEquals(
                0,
                offre.getPrixParPlace().compareTo(
                        new BigDecimal("30.00")
                )
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        assertEquals(
                2L,
                evenementRepository.countByAppliqueTrue()
        );
    }

    @Test
    void modificationAvantCreationAcceptee() {

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(changement(
                        42L, 150L,
                        TRAJET_MODIFIE, PROGRAMME,
                        4, "20.00", true, null
                ))
        );

        assertEquals(
                150L,
                consulter(42L).getDerniereVersion()
        );
    }

    @Test
    void plusieursTrajetsIndependants() {

        service.traiterEvenement(creation(42L, 500L));

        service.traiterEvenement(creation(43L, 100L));

        assertEquals(2L, offreRepository.count());

        assertEquals(
                500L,
                consulter(42L).getDerniereVersion()
        );

        assertEquals(
                100L,
                consulter(43L).getDerniereVersion()
        );
    }

    // ==========================================
    // Idempotence et collisions
    // ==========================================

    @Test
    void doublonExactNeCreePasDeuxEnregistrements() {

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(
                DOUBLON_IGNORE,
                service.traiterEvenement(event)
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());
    }

    @Test
    void collisionEventIdAutreTrajetRejetee() {

        TrajetEvent original = creation(42L, 127L);

        service.traiterEvenement(original);

        TrajetEvent collision = evenement(
                original.eventId(),
                99L,
                127L,
                TRAJET_CREE,
                PROGRAMME,
                "Tunis",
                "Tabarka",
                depart,
                arrivee,
                5,
                "25.00",
                true,
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(collision)
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());

        assertFalse(offreRepository.existsById(99L));
    }

    @Test
    void ancienneVersionIgnoreeEtHistorisee() {

        service.traiterEvenement(creation(42L, 150L));

        TrajetEvent ancien = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(ancien)
        );

        assertEquals(
                150L,
                consulter(42L).getDerniereVersion()
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(2L, evenementRepository.count());

        assertFalse(
                evenementRepository.findById(ancien.eventId())
                        .orElseThrow()
                        .isApplique()
        );
    }

    @Test
    void versionIdentiqueAutreEventIdIgnoree() {

        service.traiterEvenement(creation(42L, 127L));

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(
                        creation(42L, 127L)
                )
        );

        assertEquals(
                1L,
                evenementRepository.countByAppliqueTrue()
        );

        assertEquals(
                1L,
                evenementRepository.countByAppliqueFalse()
        );
    }

    @Test
    void doublonAncienneVersionIgnoreUneSeuleFois() {

        service.traiterEvenement(creation(42L, 150L));

        TrajetEvent ancien = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(ancien)
        );

        assertEquals(
                DOUBLON_IGNORE,
                service.traiterEvenement(ancien)
        );

        assertEquals(2L, evenementRepository.count());
    }

    // ==========================================
    // Disponibilite dynamique
    // ==========================================

    @Test
    void trajetCompletDisparaitDesRecommandations() {

        service.traiterEvenement(creation(42L, 127L));

        assertEquals(1, rechercher().size());

        service.traiterEvenement(changement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, COMPLET,
                0, "25.00", false, "COMPLET"
        ));

        assertTrue(rechercher().isEmpty());

        assertFalse(
                consulter(42L).isOffreDisponible()
        );
    }

    @Test
    void trajetRedevenuDisponibleReapparait() {

        service.traiterEvenement(changement(
                42L, 127L,
                DISPONIBILITE_MODIFIEE, COMPLET,
                0, "25.00", false, "COMPLET"
        ));

        assertTrue(rechercher().isEmpty());

        service.traiterEvenement(changement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                4, "25.00", true, null
        ));

        assertEquals(List.of(42L), ids(rechercher()));
    }

    @Test
    void placesInsuffisantesExclues() {

        service.traiterEvenement(creation(42L, 127L));

        service.traiterEvenement(changement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                2, "25.00", true, null
        ));

        assertTrue(rechercher().isEmpty());

        assertTrue(
                consulter(42L).isOffreDisponible()
        );
    }

    @Test
    void nombrePlacesExactAccepte() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 3, "25.00"
        );

        assertEquals(List.of(42L), ids(rechercher()));
    }

    @Test
    void trajetAnnuleExcluMaisConsultable() {

        service.traiterEvenement(creation(42L, 127L));

        service.traiterEvenement(changement(
                42L, 128L,
                TRAJET_ANNULE, ANNULE,
                5, "25.00", false, "ANNULE"
        ));

        assertTrue(rechercher().isEmpty());

        assertEquals(
                ANNULE,
                consulter(42L).getStatut()
        );

        assertEquals(1L, offreRepository.count());
    }

    @Test
    void trajetSupprimeConserveDerniereVersion() {

        service.traiterEvenement(creation(42L, 127L));

        service.traiterEvenement(changement(
                42L, 150L,
                TRAJET_SUPPRIME, PROGRAMME,
                5, "25.00", false, "SUPPRIME"
        ));

        assertTrue(rechercher().isEmpty());

        assertTrue(consulter(42L).isSupprime());

        assertEquals(
                150L,
                consulter(42L).getDerniereVersion()
        );

        assertEquals(
                1L,
                offreRepository.countBySupprimeTrue()
        );
    }

    @Test
    void ancienneCreationNeReactivePasSuppression() {

        service.traiterEvenement(changement(
                42L, 150L,
                TRAJET_SUPPRIME, PROGRAMME,
                5, "25.00", false, "SUPPRIME"
        ));

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(
                        creation(42L, 127L)
                )
        );

        assertTrue(consulter(42L).isSupprime());

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void ancienneCreationNeReactivePasAnnulation() {

        service.traiterEvenement(changement(
                42L, 150L,
                TRAJET_ANNULE, ANNULE,
                5, "25.00", false, "ANNULE"
        ));

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(
                        creation(42L, 127L)
                )
        );

        assertEquals(
                ANNULE,
                consulter(42L).getStatut()
        );

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void trajetTermineExclu() {

        service.traiterEvenement(changement(
                42L, 150L,
                TRAJET_MODIFIE, TERMINE,
                5, "25.00", false, "TERMINE"
        ));

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void arriveeInconnueExclue() {

        service.traiterEvenement(evenement(
                UUID.randomUUID(),
                42L, 127L,
                TRAJET_CREE, PROGRAMME,
                "Tunis", "Tabarka",
                depart, null,
                5, "25.00",
                false, "ARRIVEE_INCONNUE"
        ));

        assertTrue(rechercher().isEmpty());

        assertNull(
                consulter(42L).getDateArriveeEstimee()
        );
    }

    // ==========================================
    // Filtrage SQL des villes
    // ==========================================

    @Test
    void mauvaiseVilleDepartExclue() {

        ajouterOffre(
                42L, "Sousse", "Tabarka",
                depart, arrivee, 5, "25.00"
        );

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void mauvaiseDestinationExclue() {

        ajouterOffre(
                42L, "Tunis", "Bizerte",
                depart, arrivee, 5, "25.00"
        );

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void rechercheInsensibleALaCasse() {

        ajouterOffre(
                42L, "TUNIS", "TABARKA",
                depart, arrivee, 5, "25.00"
        );

        assertEquals(List.of(42L), ids(rechercher()));
    }

    @Test
    void rechercheAvecEspacesAcceptee() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "25.00"
        );

        List<OffreCovoiturage> resultat =
                service.rechercherOffres(
                        "  tunis  ",
                        "  tabarka  ",
                        3,
                        departMin,
                        arriveeMax,
                        BUDGET
                );

        assertEquals(List.of(42L), ids(resultat));
    }

    // ==========================================
    // Filtrage SQL des horaires
    // ==========================================

    @Test
    void departAvantCreneauExclu() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                departMin.minusMinutes(1),
                arrivee,
                5, "25.00"
        );

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void arriveeApresCreneauExclue() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart,
                arriveeMax.plusMinutes(1),
                5, "25.00"
        );

        assertTrue(rechercher().isEmpty());
    }

    @Test
    void limitesHorairesExactesAcceptees() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                departMin,
                arriveeMax,
                5, "25.00"
        );

        assertEquals(List.of(42L), ids(rechercher()));
    }

    @Test
    void departPasseAutomatiquementExclu() {

        LocalDateTime maintenant =
                LocalDateTime.now(
                        ZoneId.of("Africa/Tunis")
                ).withNano(0);

        // Simule une offre qui etait disponible
        // avant que son heure de depart soit depassee.

        TrajetEvent event = new TrajetEvent(
                UUID.randomUUID(),
                TRAJET_CREE,
                42L,
                "Tunis",
                "Tabarka",
                maintenant.minusHours(2),
                maintenant.plusHours(1),
                5,
                new BigDecimal("25.00"),
                PROGRAMME,
                true,
                null,
                Instant.now().minusSeconds(10800),
                1,
                127L
        );

        offreRepository.saveAndFlush(
                new OffreCovoiturage(event)
        );

        List<OffreCovoiturage> resultat =
                service.rechercherOffres(
                        "Tunis",
                        "Tabarka",
                        3,
                        maintenant.minusHours(3),
                        maintenant.plusHours(2),
                        BUDGET
                );

        assertTrue(resultat.isEmpty());

        assertTrue(
                consulter(42L).isOffreDisponible()
        );
    }

    // ==========================================
    // Budget total
    // ==========================================

    @Test
    void budgetTotalGroupeRespecte() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "25.00"
        );

        ajouterOffre(
                43L, "Tunis", "Tabarka",
                depart, arrivee, 5, "40.00"
        );

        assertEquals(List.of(42L), ids(rechercher()));
    }

    @Test
    void budgetExactAccepte() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "30.00"
        );

        assertEquals(
                List.of(42L),
                ids(rechercher(new BigDecimal("90.00")))
        );
    }

    @Test
    void budgetInferieurUnCentimeRefuse() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "30.00"
        );

        assertTrue(
                rechercher(
                        new BigDecimal("89.99")
                ).isEmpty()
        );
    }

    @Test
    void budgetZeroAccepteOffreGratuite() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "0.00"
        );

        ajouterOffre(
                43L, "Tunis", "Tabarka",
                depart, arrivee, 5, "10.00"
        );

        assertEquals(
                List.of(42L),
                ids(rechercher(BigDecimal.ZERO))
        );
    }

    // ==========================================
    // Classement SQL
    // ==========================================

    @Test
    void classementParPrixCroissant() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "30.00"
        );

        ajouterOffre(
                43L, "Tunis", "Tabarka",
                depart, arrivee, 5, "10.00"
        );

        ajouterOffre(
                44L, "Tunis", "Tabarka",
                depart, arrivee, 5, "20.00"
        );

        assertEquals(
                List.of(43L, 44L, 42L),
                ids(rechercher())
        );
    }

    @Test
    void prixIdentiqueClassementParArrivee() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "20.00"
        );

        ajouterOffre(
                43L, "Tunis", "Tabarka",
                depart,
                arrivee.minusMinutes(30),
                5, "20.00"
        );

        assertEquals(
                List.of(43L, 42L),
                ids(rechercher())
        );
    }

    @Test
    void prixEtArriveeIdentiquesClassementParId() {

        ajouterOffre(
                99L, "Tunis", "Tabarka",
                depart, arrivee, 5, "20.00"
        );

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "20.00"
        );

        assertEquals(
                List.of(42L, 99L),
                ids(rechercher())
        );
    }

    @Test
    void modificationPrixChangeClassement() {

        ajouterOffre(
                42L, "Tunis", "Tabarka",
                depart, arrivee, 5, "20.00"
        );

        ajouterOffre(
                43L, "Tunis", "Tabarka",
                depart, arrivee, 5, "25.00"
        );

        assertEquals(
                List.of(42L, 43L),
                ids(rechercher())
        );

        service.traiterEvenement(changement(
                43L, 101L,
                TRAJET_MODIFIE, PROGRAMME,
                5, "10.00", true, null
        ));

        assertEquals(
                List.of(43L, 42L),
                ids(rechercher())
        );
    }

    // ==========================================
    // Atomicite transactionnelle
    // ==========================================

    @Test
    void rollbackAnnuleOffreEtHistorique() {

        TrajetEvent event = creation(42L, 127L);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        statut -> {

                            service.traiterEvenement(event);

                            offreRepository.flush();

                            evenementRepository.flush();

                            assertTrue(
                                    offreRepository.existsById(42L)
                            );

                            assertTrue(
                                    evenementRepository.existsById(
                                            event.eventId()
                                    )
                            );

                            throw new IllegalStateException(
                                    "Echec volontaire apres insertion"
                            );
                        }
                )
        );

        assertEquals(0L, offreRepository.count());

        assertEquals(0L, evenementRepository.count());
    }

    @Test
    void rollbackModificationConserveAncienEtat() {

        service.traiterEvenement(creation(42L, 127L));

        TrajetEvent modification = changement(
                42L, 128L,
                TRAJET_MODIFIE, PROGRAMME,
                2, "40.00", true, null
        );

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        statut -> {

                            service.traiterEvenement(modification);

                            offreRepository.flush();

                            evenementRepository.flush();

                            assertEquals(
                                    128L,
                                    consulter(42L)
                                            .getDerniereVersion()
                            );

                            throw new IllegalStateException(
                                    "Rollback volontaire"
                            );
                        }
                )
        );

        OffreCovoiturage offre = consulter(42L);

        assertEquals(127L, offre.getDerniereVersion());

        assertEquals(5, offre.getPlacesDisponibles());

        assertEquals(
                0,
                offre.getPrixParPlace().compareTo(
                        new BigDecimal("25.00")
                )
        );

        assertEquals(1L, evenementRepository.count());

        assertFalse(
                evenementRepository.existsById(
                        modification.eventId()
                )
        );
    }

    @Test
    void evenementInvalideNePersisteRien() {

        TrajetEvent invalide = changement(
                42L, 127L,
                TRAJET_CREE, PROGRAMME,
                -5, "25.00", true, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(invalide)
        );

        assertEquals(0L, offreRepository.count());

        assertEquals(0L, evenementRepository.count());
    }

    @Test
    void evenementPeutEtreRetraiteApresRollback() {

        TrajetEvent event = creation(42L, 127L);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(
                        statut -> {

                            service.traiterEvenement(event);

                            offreRepository.flush();

                            evenementRepository.flush();

                            throw new IllegalStateException(
                                    "Echec volontaire"
                            );
                        }
                )
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(1L, offreRepository.count());

        assertEquals(1L, evenementRepository.count());
    }
}
