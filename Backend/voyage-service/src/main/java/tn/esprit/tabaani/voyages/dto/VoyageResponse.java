package tn.esprit.tabaani.voyages.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import tn.esprit.tabaani.voyages.entity.Voyage;

public record VoyageResponse(
        Long id,
        String titre,
        String description,
        String imageUrl,
        String destination,
        LocalDateTime dateDepart,
        LocalDateTime dateRetour,
        Integer nombrePlaces,
        BigDecimal prix,
        String type,
        Long organisateurId,
        String statut,
        LocalDateTime dateCreation
) {

    public static VoyageResponse from(Voyage e) {
        return new VoyageResponse(
                e.getId(),
                e.getTitre(),
                e.getDescription(),
                e.getImageUrl(),
                e.getDestination(),
                e.getDateDepart(),
                e.getDateRetour(),
                e.getNombrePlaces(),
                e.getPrix(),
                e.getType(),
                e.getOrganisateurId(),
                e.getStatut(),
                e.getDateCreation()
        );
    }
}
