package tn.esprit.tabaani.location.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import tn.esprit.tabaani.location.entities.InspectionResult;

/** Prise en charge (CHECK_IN) après vérifications USER + PAYMENT. */
public record HandoverRequest(
        @PositiveOrZero Integer odometerReading,
        String observations,
        @NotNull InspectionResult inspectionResult
) {}
