package tn.esprit.tabaani.lieux.dto;

public record VehiculeDistantDto(
        Long id,
        String make,
        String model,
        Integer seatingCapacity
) {
}