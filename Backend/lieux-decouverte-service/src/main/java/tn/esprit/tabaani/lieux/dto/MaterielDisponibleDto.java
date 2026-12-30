package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;

public record MaterielDisponibleDto(
        Long id,
        String name,
        BigDecimal pricePerDay,
        BigDecimal depositAmount
) {}