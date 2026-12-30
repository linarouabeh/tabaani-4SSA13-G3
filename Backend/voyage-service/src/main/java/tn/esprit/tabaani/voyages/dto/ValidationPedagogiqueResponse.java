package tn.esprit.tabaani.voyages.dto;

import java.time.LocalDateTime;
import tn.esprit.tabaani.voyages.entity.ValidationPedagogique;

public record ValidationPedagogiqueResponse(
        Long id,
        Long voyageId,
        Long enseignantId,
        String decision,
        String commentaire,
        LocalDateTime dateDecision
) {

    public static ValidationPedagogiqueResponse from(ValidationPedagogique e) {
        return new ValidationPedagogiqueResponse(
                e.getId(),
                e.getVoyage().getId(),
                e.getEnseignantId(),
                e.getDecision(),
                e.getCommentaire(),
                e.getDateDecision()
        );
    }
}
