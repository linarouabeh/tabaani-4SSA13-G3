
package tn.esprit.tabaani.lieux.entities;

import org.junit.jupiter.api.Test;
import tn.esprit.tabaani.lieux.dto.TrajetEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut.*;

class OffreCovoiturageTest {

    private static final LocalDateTime DEPART =
            LocalDateTime.of(2030, 6, 15, 8, 0);

    private static final LocalDateTime ARRIVEE =
            DEPART.plusHours(3);

    private static final Instant DATE_EVENEMENT =
            Instant.parse("2026-12-25T10:00:00Z");

    private TrajetEvent evenement(
            Long trajetId,
            Long version,
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            int places,
            String prix,
            boolean disponible,
            String motif
    ) {

        return new TrajetEvent(
                UUID.randomUUID(),
                type,
                trajetId,
                "Tunis",
                "Tabarka",
                DEPART,
                ARRIVEE,
                places,
                new BigDecimal(prix),
                statut,
                disponible,
                motif,
                DATE_EVENEMENT,
                1,
                version
        );
    }

    private TrajetEvent creation() {

        return evenement(
                42L, 127L,
                TRAJET_CREE, PROGRAMME,
                4, "25.00", true, null
        );
    }

    // ==========================================
    // Creation et initialisation
    // ==========================================

    @Test
    void creationOffreValide() {

        TrajetEvent event = creation();

        OffreCovoiturage offre =
                new OffreCovoiturage(event);

        assertAll(
                () -> assertEquals(42L, offre.getTrajetId()),
                () -> assertEquals("Tunis", offre.getDepart()),
                () -> assertEquals("Tabarka", offre.getDestination()),
                () -> assertEquals(DEPART, offre.getDateDepart()),
                () -> assertEquals(ARRIVEE, offre.getDateArriveeEstimee()),
                () -> assertEquals(4, offre.getPlacesDisponibles()),
                () -> assertEquals(
                        new BigDecimal("25.00"),
                        offre.getPrixParPlace()
                ),
                () -> assertEquals(PROGRAMME, offre.getStatut()),
                () -> assertTrue(offre.isOffreDisponible()),
                () -> assertFalse(offre.isSupprime()),
                () -> assertNull(offre.getMotifIndisponibilite())
        );
    }

    @Test
    void metadonneesCorrectementEnregistrees() {

        TrajetEvent event = creation();

        OffreCovoiturage offre =
                new OffreCovoiturage(event);

        assertAll(
                () -> assertEquals(
                        event.eventId(),
                        offre.getDernierEventId()
                ),
                () -> assertEquals(
                        TRAJET_CREE,
                        offre.getDernierTypeEvenement()
                ),
                () -> assertEquals(
                        DATE_EVENEMENT,
                        offre.getDateEvenement()
                ),
                () -> assertEquals(1, offre.getVersionContrat()),
                () -> assertEquals(127L, offre.getDerniereVersion()),
                () -> assertNotNull(offre.getDateSynchronisation())
        );
    }

    @Test
    void versionTechniqueInitialementNulle() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        assertNull(offre.getVersionTechnique());
    }

    @Test
    void constructeurJpaDisponible() {

        OffreCovoiturage offre =
                new OffreCovoiturage();

        assertNotNull(offre);
        assertNull(offre.getTrajetId());
    }

    // ==========================================
    // Modification
    // ==========================================

    @Test
    void modificationPrix() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 128L,
                TRAJET_MODIFIE, PROGRAMME,
                4, "30.00", true, null
        ));

        assertEquals(
                new BigDecimal("30.00"),
                offre.getPrixParPlace()
        );

        assertEquals(128L, offre.getDerniereVersion());
    }

    @Test
    void modificationVillesEtHoraires() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        TrajetEvent event = new TrajetEvent(
                UUID.randomUUID(),
                TRAJET_MODIFIE,
                42L,
                "Sousse",
                "Monastir",
                DEPART.plusHours(1),
                ARRIVEE.plusHours(1),
                5,
                new BigDecimal("15.00"),
                PROGRAMME,
                true,
                null,
                DATE_EVENEMENT.plusSeconds(60),
                1,
                128L
        );

        offre.actualiser(event);

        assertAll(
                () -> assertEquals("Sousse", offre.getDepart()),
                () -> assertEquals("Monastir", offre.getDestination()),
                () -> assertEquals(
                        DEPART.plusHours(1),
                        offre.getDateDepart()
                ),
                () -> assertEquals(
                        ARRIVEE.plusHours(1),
                        offre.getDateArriveeEstimee()
                ),
                () -> assertEquals(5, offre.getPlacesDisponibles()),
                () -> assertEquals(
                        new BigDecimal("15.00"),
                        offre.getPrixParPlace()
                )
        );
    }

    @Test
    void modificationMetadonnees() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        TrajetEvent event = evenement(
                42L, 130L,
                TRAJET_MODIFIE, PROGRAMME,
                5, "30.00", true, null
        );

        offre.actualiser(event);

        assertAll(
                () -> assertEquals(
                        event.eventId(),
                        offre.getDernierEventId()
                ),
                () -> assertEquals(
                        TRAJET_MODIFIE,
                        offre.getDernierTypeEvenement()
                ),
                () -> assertEquals(
                        130L,
                        offre.getDerniereVersion()
                )
        );
    }

    // ==========================================
    // Disponibilite
    // ==========================================

    @Test
    void diminutionPlacesSansSoustractionSupplementaire() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                2, "25.00", true, null
        ));

        assertEquals(2, offre.getPlacesDisponibles());
        assertTrue(offre.isOffreDisponible());
    }

    @Test
    void augmentationPlaces() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                6, "25.00", true, null
        ));

        assertEquals(6, offre.getPlacesDisponibles());
    }

    @Test
    void trajetCompletDevientIndisponible() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, COMPLET,
                0, "25.00", false, "COMPLET"
        ));

        assertAll(
                () -> assertFalse(offre.isOffreDisponible()),
                () -> assertEquals(0, offre.getPlacesDisponibles()),
                () -> assertEquals(COMPLET, offre.getStatut()),
                () -> assertEquals(
                        "COMPLET",
                        offre.getMotifIndisponibilite()
                )
        );
    }

    @Test
    void trajetCompletRedevenuDisponible() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 127L,
                        DISPONIBILITE_MODIFIEE, COMPLET,
                        0, "25.00", false, "COMPLET"
                ));

        offre.actualiser(evenement(
                42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                3, "25.00", true, null
        ));

        assertAll(
                () -> assertTrue(offre.isOffreDisponible()),
                () -> assertEquals(3, offre.getPlacesDisponibles()),
                () -> assertEquals(PROGRAMME, offre.getStatut()),
                () -> assertNull(offre.getMotifIndisponibilite())
        );
    }

    @Test
    void trajetTermineIndisponible() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 127L,
                        TRAJET_MODIFIE, TERMINE,
                        4, "25.00", false, "TERMINE"
                ));

        assertFalse(offre.isOffreDisponible());
        assertEquals(TERMINE, offre.getStatut());
    }

    @Test
    void arriveeInconnueConservee() {

        TrajetEvent event = new TrajetEvent(
                UUID.randomUUID(),
                TRAJET_MODIFIE,
                42L,
                "Tunis",
                "Tabarka",
                DEPART,
                null,
                4,
                new BigDecimal("25.00"),
                PROGRAMME,
                false,
                "ARRIVEE_INCONNUE",
                DATE_EVENEMENT,
                1,
                127L
        );

        OffreCovoiturage offre =
                new OffreCovoiturage(event);

        assertNull(offre.getDateArriveeEstimee());
        assertFalse(offre.isOffreDisponible());

        assertEquals(
                "ARRIVEE_INCONNUE",
                offre.getMotifIndisponibilite()
        );
    }

    // ==========================================
    // Annulation et suppression
    // ==========================================

    @Test
    void annulationMasqueOffre() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 128L,
                TRAJET_ANNULE, ANNULE,
                4, "25.00", false, "ANNULE"
        ));

        assertAll(
                () -> assertFalse(offre.isOffreDisponible()),
                () -> assertFalse(offre.isSupprime()),
                () -> assertEquals(ANNULE, offre.getStatut()),
                () -> assertEquals(
                        "ANNULE",
                        offre.getMotifIndisponibilite()
                ),
                () -> assertEquals(128L, offre.getDerniereVersion())
        );
    }

    @Test
    void suppressionConserveDerniereVersion() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 130L,
                TRAJET_SUPPRIME, PROGRAMME,
                4, "25.00", false, "SUPPRIME"
        ));

        assertAll(
                () -> assertTrue(offre.isSupprime()),
                () -> assertFalse(offre.isOffreDisponible()),
                () -> assertEquals(42L, offre.getTrajetId()),
                () -> assertEquals(130L, offre.getDerniereVersion()),
                () -> assertEquals(
                        "SUPPRIME",
                        offre.getMotifIndisponibilite()
                )
        );
    }

    @Test
    void suppressionConserveStatutMetier() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 130L,
                        TRAJET_SUPPRIME, ANNULE,
                        4, "25.00", false, "SUPPRIME"
                ));

        assertTrue(offre.isSupprime());
        assertEquals(ANNULE, offre.getStatut());
    }

    @Test
    void suppressionRecueAvantCreation() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 150L,
                        TRAJET_SUPPRIME, PROGRAMME,
                        4, "25.00", false, "SUPPRIME"
                ));

        assertTrue(offre.isSupprime());
        assertFalse(offre.isOffreDisponible());
        assertEquals(150L, offre.getDerniereVersion());
    }

    // ==========================================
    // Gestion des versions
    // ==========================================

    @Test
    void ancienneVersionIgnoree() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 126L,
                TRAJET_MODIFIE, PROGRAMME,
                8, "5.00", true, null
        ));

        assertAll(
                () -> assertEquals(127L, offre.getDerniereVersion()),
                () -> assertEquals(4, offre.getPlacesDisponibles()),
                () -> assertEquals(
                        new BigDecimal("25.00"),
                        offre.getPrixParPlace()
                )
        );
    }

    @Test
    void versionIdentiqueIgnoree() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 127L,
                TRAJET_MODIFIE, PROGRAMME,
                9, "10.00", true, null
        ));

        assertEquals(4, offre.getPlacesDisponibles());
        assertEquals(127L, offre.getDerniereVersion());
    }

    @Test
    void doublonExactSansModification() {

        TrajetEvent event = creation();

        OffreCovoiturage offre =
                new OffreCovoiturage(event);

        Instant synchronisation =
                offre.getDateSynchronisation();

        offre.actualiser(event);

        assertEquals(
                synchronisation,
                offre.getDateSynchronisation()
        );

        assertEquals(
                event.eventId(),
                offre.getDernierEventId()
        );
    }

    @Test
    void sautDeVersionAccepte() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        offre.actualiser(evenement(
                42L, 200L,
                TRAJET_MODIFIE, PROGRAMME,
                6, "30.00", true, null
        ));

        assertEquals(200L, offre.getDerniereVersion());
        assertEquals(6, offre.getPlacesDisponibles());
    }

    @Test
    void ancienneCreationNeReactivePasOffreAnnulee() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 130L,
                        TRAJET_ANNULE, ANNULE,
                        4, "25.00", false, "ANNULE"
                ));

        offre.actualiser(creation());

        assertFalse(offre.isOffreDisponible());
        assertEquals(ANNULE, offre.getStatut());
        assertEquals(130L, offre.getDerniereVersion());
    }

    @Test
    void ancienneCreationNeReactivePasOffreSupprimee() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        42L, 150L,
                        TRAJET_SUPPRIME, PROGRAMME,
                        4, "25.00", false, "SUPPRIME"
                ));

        offre.actualiser(creation());

        assertTrue(offre.isSupprime());
        assertFalse(offre.isOffreDisponible());
        assertEquals(150L, offre.getDerniereVersion());
    }

    @Test
    void ancienneVersionNeModifiePasMetadonnees() {

        TrajetEvent event = creation();

        OffreCovoiturage offre =
                new OffreCovoiturage(event);

        Instant synchronisation =
                offre.getDateSynchronisation();

        offre.actualiser(evenement(
                42L, 100L,
                TRAJET_MODIFIE, PROGRAMME,
                8, "10.00", true, null
        ));

        assertAll(
                () -> assertEquals(
                        event.eventId(),
                        offre.getDernierEventId()
                ),
                () -> assertEquals(
                        TRAJET_CREE,
                        offre.getDernierTypeEvenement()
                ),
                () -> assertEquals(
                        synchronisation,
                        offre.getDateSynchronisation()
                )
        );
    }

    // ==========================================
    // Protection de l'identite du trajet
    // ==========================================

    @Test
    void evenementAutreTrajetRefuse() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation());

        TrajetEvent autreTrajet = evenement(
                99L, 128L,
                TRAJET_MODIFIE, PROGRAMME,
                8, "10.00", true, null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> offre.actualiser(autreTrajet)
        );

        assertEquals(42L, offre.getTrajetId());
        assertEquals(127L, offre.getDerniereVersion());
        assertEquals(4, offre.getPlacesDisponibles());
    }
}
