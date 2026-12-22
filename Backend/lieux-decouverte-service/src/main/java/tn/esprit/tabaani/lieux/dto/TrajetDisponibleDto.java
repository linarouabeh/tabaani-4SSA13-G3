package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TrajetDisponibleDto(
        Long id,
        String depart,
        String destination,
        LocalDateTime dateDepart,
        LocalDateTime dateArriveeEstimee,
        Integer placesDisponibles,
        BigDecimal prixParPlace,
        String statut
) {
}