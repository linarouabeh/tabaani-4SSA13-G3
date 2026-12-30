package com.exemple.reclamation.dto;

import com.exemple.reclamation.entity.Reclamation;
import java.time.LocalDateTime;

public record ReclamationResponse(
        Long id,
        String titre,
        String description,
        LocalDateTime dateCreation,
        Long categorieId,
        Long statutId,
        Long utilisateurId,
        String referenceType,
        Long referenceId) {

    public static ReclamationResponse from(Reclamation reclamation) {
        return new ReclamationResponse(
                reclamation.getId(),
                reclamation.getTitre(),
                reclamation.getDescription(),
                reclamation.getDateCreation(),
                reclamation.getCategorieId(),
                reclamation.getStatutId(),
                reclamation.getUtilisateurId(),
                reclamation.getReferenceType(),
                reclamation.getReferenceId());
    }
}
