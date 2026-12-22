package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;

public record DevisLocationDto(
        Long vehicleId,
        Boolean available,
        BigDecimal totalAmount,
        BigDecimal depositAmount
) {
}