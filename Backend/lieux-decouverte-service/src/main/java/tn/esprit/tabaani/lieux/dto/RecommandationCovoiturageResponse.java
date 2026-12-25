
package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RecommandationCovoiturageResponse(

        String depart,
        String destination,
        Integer nombrePersonnes,
        LocalDateTime departMin,
        LocalDateTime arriveeMax,
        BigDecimal budget,
        boolean solutionTrouvee,
        int nombreOffres,
        OffreCovoiturageResponse meilleureOffre,
        List<OffreCovoiturageResponse> offres,
        String sourceDonnees,
        String message

) {
}
