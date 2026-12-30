package tn.esprit.awd.vehiclerental.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import tn.esprit.awd.vehiclerental.entity.InspectionResult;

/** Prise en charge (CHECK_IN) après vérifications USER + PAYMENT. */
public record HandoverRequest(
        @PositiveOrZero Integer odometerReading,
        String observations,
        @NotNull InspectionResult inspectionResult
) {}
