package tn.esprit.tabaani.location.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.tabaani.location.entities.VehicleStatus;

public record VehicleStatusRequest(@NotNull VehicleStatus status) {}
