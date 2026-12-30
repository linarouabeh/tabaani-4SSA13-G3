package tn.esprit.tabaani.location.dto;

import java.math.BigDecimal;

public record DevisResponse(Long vehicleId, Boolean available, BigDecimal totalAmount, BigDecimal depositAmount) {}
