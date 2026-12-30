package tn.esprit.tabaani.location.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import tn.esprit.tabaani.location.entities.InspectionResult;
import tn.esprit.tabaani.location.entities.InspectionType;

public record InspectionRequest(@NotNull InspectionType inspectionType, @PositiveOrZero Integer odometerReading,
                                String observations, String damageReport, @NotNull InspectionResult inspectionResult) {}
