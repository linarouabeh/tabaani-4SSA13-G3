package tn.esprit.awd.vehiclerental.messaging;

import java.math.BigDecimal;

/** Annulation d'une réservation CONFIRMEE → demande de remboursement caution. */
public record ReservationCancelledEvent(Long reservationId, Long customerId, BigDecimal depositAmount) {}
