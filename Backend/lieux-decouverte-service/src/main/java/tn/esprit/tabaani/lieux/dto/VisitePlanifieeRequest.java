
package tn.esprit.tabaani.lieux.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.Set;

public record VisitePlanifieeRequest(

        @NotNull
        @Positive
        Long lieuId,

        @NotNull
        @Positive
        Long voyageId,

        @NotNull
        @Positive
        Long etapeId,

        @NotNull
        LocalDateTime dateDebut,

        @NotNull
        LocalDateTime dateFin,

        @NotEmpty
        Set<@NotNull @Positive Long> trajetIds

) {
}
