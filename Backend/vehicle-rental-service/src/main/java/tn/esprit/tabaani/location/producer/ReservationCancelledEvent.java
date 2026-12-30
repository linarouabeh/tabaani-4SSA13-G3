package tn.esprit.tabaani.location.producer;

import java.math.BigDecimal;

/** Annulation d'une réservation CONFIRMEE → demande de remboursement caution. */
public record ReservationCancelledEvent(Long reservationId, String customerSubject, BigDecimal depositAmount) {}
