package tn.esprit.tabaani.location.producer;

import java.math.BigDecimal;

/** Événement applicatif local (après commit → publication RabbitMQ deposit.requested). */
public record ReservationRequestedEvent(Long reservationId, String customerSubject, BigDecimal depositAmount) {}
