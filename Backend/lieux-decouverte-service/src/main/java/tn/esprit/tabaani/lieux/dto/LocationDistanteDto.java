package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;

public record LocationDistanteDto(
        Long id,
        Long vehicleId,
        Long customerId,
        LocalDateTime pickupDateTime,
        LocalDateTime returnDateTime,
        String status
) {
}