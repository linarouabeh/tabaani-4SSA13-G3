package tn.esprit.tabaani.location.dto;

import tn.esprit.tabaani.location.entities.RentalReservation;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ReservationResponse(Long id, Long vehicleId, Long customerId, LocalDateTime pickupDateTime,
                                  LocalDateTime returnDateTime, BigDecimal totalAmount, BigDecimal depositAmount,
                                  String status, String customerSubject) {
    public static ReservationResponse from(RentalReservation r) {
        return new ReservationResponse(r.getId(), r.getVehicle().getId(), r.getCustomerId(), r.getPickupDateTime(),
                r.getReturnDateTime(), r.getTotalAmount(), r.getDepositAmount(), r.getStatus().name(), r.getCustomerSubject());
    }
}
