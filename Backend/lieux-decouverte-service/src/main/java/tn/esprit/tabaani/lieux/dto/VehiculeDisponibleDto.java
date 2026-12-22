package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;

public record VehiculeDisponibleDto(
        Long id,
        String make,
        String model,
        Integer seatingCapacity,
        String city,
        BigDecimal pricePerDay,
        BigDecimal depositAmount,
        String status
) {
}