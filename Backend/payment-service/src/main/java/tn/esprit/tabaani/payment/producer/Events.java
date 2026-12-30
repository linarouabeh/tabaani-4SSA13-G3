package tn.esprit.tabaani.payment.producer;


import java.math.BigDecimal;

/** Mêmes contrats JSON que dans VEHICLE-RENTAL-SERVICE. */
public final class Events {
    private Events() {}
    public record DepositRequestedEvent(Long reservationId, String customerSubject, BigDecimal amount) {}
    public record DepositResultEvent(Long reservationId, String status, String reason) {}
    public record DepositRefundRequestedEvent(Long reservationId, String customerSubject, BigDecimal amount) {}
    public record DepositRefundedEvent(Long reservationId, String status) {}
}
