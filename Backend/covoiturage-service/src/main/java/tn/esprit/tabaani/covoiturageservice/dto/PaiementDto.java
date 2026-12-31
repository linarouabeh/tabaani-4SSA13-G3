package tn.esprit.tabaani.covoiturageservice.dto;

import java.math.BigDecimal;

public record PaiementDto(Long id, Long tripId, Long reservationId, Long payerId,
                          BigDecimal amount, String currency, String status) {
}
