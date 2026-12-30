package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OptionTransportDto(

        Long offreId,

        String typeTransport,

        String description,

        Integer capacite,

        Integer personnesAffectees,

        BigDecimal cout,

        BigDecimal caution,

        LocalDateTime heureDepart,

        LocalDateTime heureArrivee

) {
}