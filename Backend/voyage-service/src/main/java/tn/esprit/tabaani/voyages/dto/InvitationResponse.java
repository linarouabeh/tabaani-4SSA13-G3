package tn.esprit.tabaani.voyages.dto;

import java.time.LocalDateTime;
import tn.esprit.tabaani.voyages.entity.Invitation;

public record InvitationResponse(
        Long id,
        Long voyageId,
        Long expediteurId,
        Long destinataireId,
        LocalDateTime dateEnvoi,
        String statut
) {

    public static InvitationResponse from(Invitation e) {
        return new InvitationResponse(
                e.getId(),
                e.getVoyage().getId(),
                e.getExpediteurId(),
                e.getDestinataireId(),
                e.getDateEnvoi(),
                e.getStatut()
        );
    }
}
