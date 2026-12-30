
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.Test;
import tn.esprit.tabaani.lieux.dto.TrajetEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut.*;

class TrajetEventValidatorTest {

    private final TrajetEventValidator validator =
            new TrajetEventValidator();

    private static final LocalDateTime DEPART =
            LocalDateTime.of(2030, 6, 15, 8, 0);

    private static final LocalDateTime ARRIVEE =
            DEPART.plusHours(3);

    private static final BigDecimal PRIX =
            new BigDecimal("25.00");

    private TrajetEvent evenement(
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            Integer places,
            BigDecimal prix,
            Boolean disponible,
            String motif,
            LocalDateTime arrivee
    ) {
        return new TrajetEvent(
                UUID.randomUUID(),
                type,
                42L,
                "Tunis",
                "Tabarka",
                DEPART,
                arrivee,
                places,
                prix,
                statut,
                disponible,
                motif,
                Instant.now(),
                1,
                127L
        );
    }

    private TrajetEvent evenementValide() {
        return evenement(
                TRAJET_CREE,
                PROGRAMME,
                4,
                PRIX,
                true,
                null,
                ARRIVEE
        );
    }

    private void invalide(TrajetEvent event) {
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.valider(event)
        );
    }

    // ==========================================
    // Evenements valides
    // ==========================================

    @Test
    void creationValide() {
        assertDoesNotThrow(
                () -> validator.valider(evenementValide())
        );
    }

    @Test
    void modificationValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_MODIFIE, PROGRAMME,
                        5, PRIX, true, null, ARRIVEE)
        ));
    }

    @Test
    void disponibiliteModifieeValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(DISPONIBILITE_MODIFIEE,
                        PROGRAMME, 2, PRIX,
                        true, null, ARRIVEE)
        ));
    }

    @Test
    void trajetCompletValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(DISPONIBILITE_MODIFIEE,
                        COMPLET, 0, PRIX,
                        false, "COMPLET", ARRIVEE)
        ));
    }

    @Test
    void trajetProgrammeSansPlacesValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(DISPONIBILITE_MODIFIEE,
                        PROGRAMME, 0, PRIX,
                        false, "COMPLET", ARRIVEE)
        ));
    }

    @Test
    void annulationValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_ANNULE, ANNULE,
                        4, PRIX, false, "ANNULE", ARRIVEE)
        ));
    }

    @Test
    void suppressionValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_SUPPRIME, PROGRAMME,
                        4, PRIX, false, "SUPPRIME", ARRIVEE)
        ));
    }

    @Test
    void trajetTermineValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_MODIFIE, TERMINE,
                        4, PRIX, false, "TERMINE", ARRIVEE)
        ));
    }

    @Test
    void arriveeInconnueValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_MODIFIE, PROGRAMME,
                        4, PRIX, false,
                        "ARRIVEE_INCONNUE", null)
        ));
    }

    @Test
    void prixZeroValide() {
        assertDoesNotThrow(() -> validator.valider(
                evenement(TRAJET_CREE, PROGRAMME,
                        4, BigDecimal.ZERO,
                        true, null, ARRIVEE)
        ));
    }

    // ==========================================
    // Validation des metadonnees
    // ==========================================

    @Test
    void evenementNullRefuse() {
        invalide(null);
    }

    @Test
    void eventIdNullRefuse() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                null, e.eventType(), e.trajetId(),
                e.depart(), e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                e.versionContrat(), e.version()
        ));
    }

    @Test
    void typeNullRefuse() {
        invalide(evenement(
                null, PROGRAMME, 4,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void trajetIdZeroRefuse() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), 0L,
                e.depart(), e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                e.versionContrat(), e.version()
        ));
    }

    @Test
    void versionContratIncompatibleRefusee() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), e.trajetId(),
                e.depart(), e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                2, e.version()
        ));
    }

    @Test
    void versionZeroRefusee() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), e.trajetId(),
                e.depart(), e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                1, 0L
        ));
    }

    @Test
    void dateEvenementNullRefusee() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), e.trajetId(),
                e.depart(), e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), null,
                e.versionContrat(), e.version()
        ));
    }

    // ==========================================
    // Validation des villes et horaires
    // ==========================================

    @Test
    void departVideRefuse() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), e.trajetId(),
                " ", e.destination(),
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                e.versionContrat(), e.version()
        ));
    }

    @Test
    void destinationVideRefusee() {
        TrajetEvent e = evenementValide();

        invalide(new TrajetEvent(
                e.eventId(), e.eventType(), e.trajetId(),
                e.depart(), "",
                e.dateDepart(), e.dateArriveeEstimee(),
                e.placesDisponibles(), e.prixParPlace(),
                e.statut(), e.offreDisponible(),
                e.motifIndisponibilite(), e.dateEvenement(),
                e.versionContrat(), e.version()
        ));
    }

    @Test
    void arriveeAvantDepartRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                PRIX, true, null,
                DEPART.minusHours(1)
        ));
    }

    @Test
    void arriveeEgaleDepartRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                PRIX, true, null, DEPART
        ));
    }

    // ==========================================
    // Validation des places et des prix
    // ==========================================

    @Test
    void placesNegativesRefusees() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, -1,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void placesNullRefusees() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, null,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void prixNegatifRefuse() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                new BigDecimal("-10"),
                true, null, ARRIVEE
        ));
    }

    @Test
    void prixNullRefuse() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                null, true, null, ARRIVEE
        ));
    }

    @Test
    void prixTropGrandRefuse() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                new BigDecimal("100000000.00"),
                true, null, ARRIVEE
        ));
    }

    @Test
    void prixTroisDecimalesRefuse() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                new BigDecimal("25.123"),
                true, null, ARRIVEE
        ));
    }

    // ==========================================
    // Coherence metier
    // ==========================================

    @Test
    void statutNullRefuse() {
        invalide(evenement(
                TRAJET_CREE, null, 4,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void disponibiliteNullRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                PRIX, null, null, ARRIVEE
        ));
    }

    @Test
    void offreDisponibleSansPlacesRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 0,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void offreDisponibleSansArriveeRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                PRIX, true, null, null
        ));
    }

    @Test
    void offreDisponibleAvecMotifRefusee() {
        invalide(evenement(
                TRAJET_CREE, PROGRAMME, 4,
                PRIX, true, "COMPLET", ARRIVEE
        ));
    }

    @Test
    void offreIndisponibleSansMotifRefusee() {
        invalide(evenement(
                TRAJET_MODIFIE, PROGRAMME, 4,
                PRIX, false, null, ARRIVEE
        ));
    }

    @Test
    void motifInconnuRefuse() {
        invalide(evenement(
                TRAJET_MODIFIE, PROGRAMME, 4,
                PRIX, false, "INCONNU", ARRIVEE
        ));
    }

    @Test
    void trajetAnnuleDisponibleRefuse() {
        invalide(evenement(
                TRAJET_ANNULE, ANNULE, 4,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void annulationAvecStatutProgrammeRefusee() {
        invalide(evenement(
                TRAJET_ANNULE, PROGRAMME, 4,
                PRIX, false, "ANNULE", ARRIVEE
        ));
    }

    @Test
    void suppressionDisponibleRefusee() {
        invalide(evenement(
                TRAJET_SUPPRIME, PROGRAMME, 4,
                PRIX, true, null, ARRIVEE
        ));
    }

    @Test
    void suppressionAvecMauvaisMotifRefusee() {
        invalide(evenement(
                TRAJET_SUPPRIME, PROGRAMME, 4,
                PRIX, false, "COMPLET", ARRIVEE
        ));
    }

    @Test
    void motifSupprimeHorsSuppressionRefuse() {
        invalide(evenement(
                TRAJET_MODIFIE, PROGRAMME, 4,
                PRIX, false, "SUPPRIME", ARRIVEE
        ));
    }

    @Test
    void motifIncompatibleAvecStatutRefuse() {
        invalide(evenement(
                TRAJET_MODIFIE, TERMINE, 4,
                PRIX, false, "ANNULE", ARRIVEE
        ));
    }

    @Test
    void arriveeInconnueAvecArriveeRenseigneeRefusee() {
        invalide(evenement(
                TRAJET_MODIFIE, PROGRAMME, 4,
                PRIX, false, "ARRIVEE_INCONNUE", ARRIVEE
        ));
    }
}
