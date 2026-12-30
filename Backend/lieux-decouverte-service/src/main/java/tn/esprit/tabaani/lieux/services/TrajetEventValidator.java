
package tn.esprit.tabaani.lieux.services;

import org.springframework.stereotype.Component;
import tn.esprit.tabaani.lieux.dto.TrajetEvent;

import java.math.BigDecimal;
import java.util.Set;

@Component
public class TrajetEventValidator {

    private static final int VERSION_CONTRAT_SUPPORTEE = 1;

    private static final Set<String> MOTIFS_AUTORISES = Set.of(
            "COMPLET",
            "ANNULE",
            "TERMINE",
            "SUPPRIME",
            "DEPART_PASSE",
            "ARRIVEE_INCONNUE"
    );

    public void valider(TrajetEvent event) {

        exiger(event != null,
                "L'événement ne peut pas être nul.");

        exiger(event.eventId() != null,
                "EventId obligatoire.");

        exiger(event.eventType() != null,
                "Type d'événement obligatoire.");

        exiger(event.trajetId() != null
                        && event.trajetId() > 0,
                "Identifiant du trajet invalide.");

        exiger(event.versionContrat() != null
                        && event.versionContrat()
                        == VERSION_CONTRAT_SUPPORTEE,
                "Version du contrat non supportée.");

        exiger(event.version() != null
                        && event.version() > 0,
                "Version de l'événement invalide.");

        exiger(event.dateEvenement() != null,
                "Date de l'événement obligatoire.");

        exiger(event.depart() != null
                        && !event.depart().isBlank()
                        && event.depart().length() <= 255,
                "Ville de départ invalide.");

        exiger(event.destination() != null
                        && !event.destination().isBlank()
                        && event.destination().length() <= 255,
                "Ville de destination invalide.");

        exiger(event.dateDepart() != null,
                "Date de départ obligatoire.");

        if (event.dateArriveeEstimee() != null) {

            exiger(event.dateArriveeEstimee()
                            .isAfter(event.dateDepart()),
                    "L'arrivée doit être après le départ.");
        }

        exiger(event.placesDisponibles() != null
                        && event.placesDisponibles() >= 0,
                "Nombre de places disponibles invalide.");

        exiger(event.prixParPlace() != null
                        && event.prixParPlace().signum() >= 0,
                "Prix par place invalide.");

        exiger(event.prixParPlace().compareTo(
                        new BigDecimal("99999999.99")) <= 0,
                "Prix supérieur à la capacité de stockage.");

        exiger(event.prixParPlace()
                        .stripTrailingZeros().scale() <= 2,
                "Le prix doit avoir au maximum deux décimales.");

        exiger(event.statut() != null,
                "Statut du trajet obligatoire.");

        exiger(event.offreDisponible() != null,
                "Disponibilité de l'offre obligatoire.");

        validerDisponibilite(event);
    }

    private void validerDisponibilite(TrajetEvent event) {

        String motif = event.motifIndisponibilite();

        if (event.offreDisponible()) {

            exiger(motif == null,
                    "Une offre disponible ne doit pas avoir de motif.");

            exiger(event.statut()
                            == TrajetEvent.Statut.PROGRAMME,
                    "Une offre disponible doit être programmée.");

            exiger(event.placesDisponibles() > 0,
                    "Une offre disponible doit avoir des places.");

            exiger(event.dateArriveeEstimee() != null,
                    "Une offre disponible doit avoir une arrivée.");

        } else {

            exiger(motif != null
                            && MOTIFS_AUTORISES.contains(motif),
                    "Motif d'indisponibilité invalide.");
        }

        if (event.eventType()
                == TrajetEvent.Type.TRAJET_SUPPRIME) {

            exiger(!event.offreDisponible()
                            && "SUPPRIME".equals(motif),
                    "Une offre supprimée doit être indisponible.");

            return;
        }

        exiger(!"SUPPRIME".equals(motif),
                "Motif SUPPRIME réservé aux suppressions.");

        if (event.eventType()
                == TrajetEvent.Type.TRAJET_ANNULE) {

            exiger(event.statut()
                            == TrajetEvent.Statut.ANNULE
                            && !event.offreDisponible()
                            && "ANNULE".equals(motif),
                    "Événement d'annulation incohérent.");
        }

        if (event.statut() != TrajetEvent.Statut.PROGRAMME) {

            exiger(!event.offreDisponible()
                            && event.statut().name().equals(motif),
                    "Le motif ne correspond pas au statut.");

        } else if (event.placesDisponibles() == 0) {

            exiger(!event.offreDisponible()
                            && "COMPLET".equals(motif),
                    "Un trajet sans places doit être complet.");

        } else if (!event.offreDisponible()) {

            exiger("DEPART_PASSE".equals(motif)
                            || ("ARRIVEE_INCONNUE".equals(motif)
                            && event.dateArriveeEstimee() == null),
                    "Motif incompatible avec l'état du trajet.");
        }
    }

    private void exiger(boolean condition, String message) {

        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
