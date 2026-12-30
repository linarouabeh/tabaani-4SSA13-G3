
package tn.esprit.tabaani.lieux.dto;

import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record OffreCovoiturageResponse(

        Long trajetId,
        String depart,
        String destination,
        LocalDateTime dateDepart,
        LocalDateTime dateArriveeEstimee,
        Integer placesDisponibles,
        BigDecimal prixParPlace,
        BigDecimal coutTotal,
        String statut,
        boolean offreDisponible,
        boolean supprime,
        String motifIndisponibilite,
        Long derniereVersion,
        Instant dateEvenement,
        Instant dateSynchronisation

) {

    public static OffreCovoiturageResponse depuis(
            OffreCovoiturage offre,
            Integer nombrePersonnes
    ) {

        BigDecimal coutTotal = nombrePersonnes == null
                ? null
                : offre.getPrixParPlace().multiply(
                BigDecimal.valueOf(nombrePersonnes)
        );

        return new OffreCovoiturageResponse(

                offre.getTrajetId(),
                offre.getDepart(),
                offre.getDestination(),
                offre.getDateDepart(),
                offre.getDateArriveeEstimee(),
                offre.getPlacesDisponibles(),
                offre.getPrixParPlace(),
                coutTotal,
                offre.getStatut().name(),
                offre.isOffreDisponible(),
                offre.isSupprime(),
                offre.getMotifIndisponibilite(),
                offre.getDerniereVersion(),
                offre.getDateEvenement(),
                offre.getDateSynchronisation()
        );
    }
}
