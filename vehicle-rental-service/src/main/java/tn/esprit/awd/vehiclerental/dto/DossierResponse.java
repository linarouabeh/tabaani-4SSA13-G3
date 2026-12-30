package tn.esprit.awd.vehiclerental.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Vue agrégée réservation + client (USER) + caution (PAYMENT). */
public record DossierResponse(
        ReservationResponse reservation,
        CustomerSnapshot customer,
        DepositSnapshot deposit,
        String eligibility
) {
    public record CustomerSnapshot(Long id, String fullName, String email, String phone, String city, String role, Boolean active) {}
    public record DepositSnapshot(Long paymentId, BigDecimal amount, String status, String failureReason, LocalDateTime processedAt) {}
}
