package tn.esprit.tabaani.location.producer;

import java.math.BigDecimal;

/** Contrats d'événements échangés avec PAYMENT-SERVICE / NOTIFICATION-SERVICE. */
public final class Events {
    private Events() {}

    /** Demande de prélèvement de la caution (publiée à la création d'une réservation). */
    public record DepositRequestedEvent(Long reservationId, String customerSubject, BigDecimal amount) {}

    /** Résultat du prélèvement : status = SUCCEEDED ou FAILED. */
    public record DepositResultEvent(Long reservationId, String status, String reason) {
        public boolean succeeded() { return "SUCCEEDED".equals(status); }
    }

    /** Demande de remboursement de caution après annulation d'une réservation CONFIRMEE. */
    public record DepositRefundRequestedEvent(Long reservationId, String customerSubject, BigDecimal amount) {}

    /** Confirmation de remboursement : status = REFUNDED. */
    public record DepositRefundedEvent(Long reservationId, String status) {
        public boolean refunded() { return "REFUNDED".equals(status); }
    }

    /** Fin de location (après CHECK_OUT) — destinée aux notifications. */
    public record RentalCompletedEvent(Long reservationId, Long vehicleId, String customerSubject,
                                       String inspectionResult, boolean hasDamage) {}
}
