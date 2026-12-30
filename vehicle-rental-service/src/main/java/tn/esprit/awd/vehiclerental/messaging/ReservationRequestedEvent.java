package tn.esprit.awd.vehiclerental.messaging;

import java.math.BigDecimal;

/** Événement applicatif local (après commit → publication RabbitMQ deposit.requested). */
public record ReservationRequestedEvent(Long reservationId, Long customerId, BigDecimal depositAmount) {}
