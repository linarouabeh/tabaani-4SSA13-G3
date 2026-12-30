package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SolutionTransportDto(

        String typeSolution,

        List<OptionTransportDto> options,

        Integer nombreVehicules,

        Integer nombrePersonnes,

        BigDecimal coutTotal,

        BigDecimal coutParPersonne,

        BigDecimal cautionTotale,

        LocalDateTime heureArrivee,

        String justification

) {
}