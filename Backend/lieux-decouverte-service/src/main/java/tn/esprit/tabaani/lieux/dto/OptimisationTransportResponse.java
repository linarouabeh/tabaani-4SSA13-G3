package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.util.List;

public record OptimisationTransportResponse(

        Long lieuId,

        String nomLieu,

        String villeDepart,

        String villeDestination,

        Integer nombrePersonnes,

        PreferenceTransport preference,

        boolean solutionTrouvee,

        SolutionTransportDto solutionRecommandee,

        List<SolutionTransportDto> alternatives,

        BigDecimal economieRealisee,

        String referenceComparaison,

        boolean resultatPartiel,

        List<String> avertissements,

        String message

) {
}