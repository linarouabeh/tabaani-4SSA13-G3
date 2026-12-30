package tn.esprit.tabaani.location.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record ReservationRequest(@NotNull Long vehicleId, Long customerId,
                                 @NotNull @Future LocalDateTime pickupDateTime,
                                 @NotNull @Future LocalDateTime returnDateTime) {}
