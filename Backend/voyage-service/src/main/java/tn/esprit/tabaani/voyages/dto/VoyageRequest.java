package tn.esprit.tabaani.voyages.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VoyageRequest(
        String titre,
        String description,
        String imageUrl,
        String destination,
        LocalDateTime dateDepart,
        LocalDateTime dateRetour,
        Integer nombrePlaces,
        BigDecimal prix,
        String type,
        Long organisateurId
) {}
