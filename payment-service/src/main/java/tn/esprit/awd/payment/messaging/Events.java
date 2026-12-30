package tn.esprit.awd.payment.messaging;

import java.math.BigDecimal;

/** Mêmes contrats JSON que dans VEHICLE-RENTAL-SERVICE. */
public final class Events {
    private Events() {}
    public record DepositRequestedEvent(Long reservationId, Long customerId, BigDecimal amount) {}
    public record DepositResultEvent(Long reservationId, String status, String reason) {}
    public record DepositRefundRequestedEvent(Long reservationId, Long customerId, BigDecimal amount) {}
    public record DepositRefundedEvent(Long reservationId, String status) {}
}
