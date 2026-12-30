package tn.esprit.tabaani.voyages.dto;

import java.time.LocalDateTime;
import tn.esprit.tabaani.voyages.entity.Participation;

public record ParticipationResponse(
        Long id,
        Long voyageId,
        Long utilisateurId,
        LocalDateTime dateInscription,
        String statut
) {

    public static ParticipationResponse from(Participation e) {
        return new ParticipationResponse(
                e.getId(),
                e.getVoyage().getId(),
                e.getUtilisateurId(),
                e.getDateInscription(),
                e.getStatut()
        );
    }
}
