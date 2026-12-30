package tn.esprit.tabaani.voyages.dto;

import java.time.LocalDateTime;

public record EtapeRequest(
        String nom,
        String description,
        String adresse,
        Integer ordre,
        Long lieuId,
        LocalDateTime dateArrivee,
        LocalDateTime dateDepart
) {}
