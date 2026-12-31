package tn.esprit.marketplace.event;

import java.time.LocalDate;

// Publié pour les autres services : gear.reservation.created / confirmed / cancelled / returned / settled
public record GearReservationEvent(Long reservationId, Long gearId, String gearName, Long ownerId,
                                   Long renterId, Long tripId, String status,
                                   LocalDate startDate, LocalDate endDate, String reason) {}
