
package tn.esprit.tabaani.lieux.dto;

import tn.esprit.tabaani.lieux.entities.StatutTransport;

import java.time.LocalDateTime;
import java.util.Set;

public record VisitePlanifieeResponse(

        Long id,
        Long lieuId,
        Long voyageId,
        Long etapeId,
        LocalDateTime dateDebut,
        LocalDateTime dateFin,
        Set<Long> trajetIds,
        StatutTransport statutTransport

) {
}
