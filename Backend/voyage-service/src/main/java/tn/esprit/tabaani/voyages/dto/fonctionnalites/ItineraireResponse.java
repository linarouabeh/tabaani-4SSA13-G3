package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.time.LocalDateTime;
import java.util.List;

/** F1 - Resultat de l'optimiseur d'itineraire. */
public record ItineraireResponse(
        Long voyageId,
        double distanceAvantKm,
        double distanceApresKm,
        double gainKm,
        boolean applique,
        boolean donneesDemo,
        List<EtapePlanifiee> etapes,
        List<String> avertissements
) {
    public record EtapePlanifiee(
            Long etapeId,
            String nom,
            Long lieuId,
            int ordre,
            LocalDateTime arrivee,
            LocalDateTime depart,
            double distanceDepuisPrecedenteKm,
            boolean depasseDateRetour
    ) {}
}
