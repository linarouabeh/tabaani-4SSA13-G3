package com.exemple.reclamation.dto;

import com.exemple.reclamation.entity.Reclamation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReclamationRequest(
        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 200, message = "Le titre ne peut pas dépasser 200 caractères")
        String titre,
        @NotBlank(message = "La description est obligatoire")
        @Size(max = 5000, message = "La description ne peut pas dépasser 5000 caractères")
        String description,
        @Positive(message = "L'identifiant de catégorie doit être positif")
        Long categorieId,
        @Positive(message = "L'identifiant de statut doit être positif")
        Long statutId,
        @Positive(message = "L'identifiant utilisateur doit être positif")
        Long utilisateurId,
        @Size(max = 30, message = "Le type de référence ne peut pas dépasser 30 caractères")
        String referenceType,
        @Positive(message = "L'identifiant de référence doit être positif")
        Long referenceId) {

    public Reclamation toEntity() {
        Reclamation reclamation = new Reclamation();
        reclamation.setTitre(titre);
        reclamation.setDescription(description);
        reclamation.setCategorieId(categorieId);
        reclamation.setStatutId(statutId);
        reclamation.setUtilisateurId(utilisateurId);
        reclamation.setReferenceType(referenceType);
        reclamation.setReferenceId(referenceId);
        return reclamation;
    }
}
