package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;

public record EtapeDistanteDto(
        Long id,
        Integer ordre,
        LocalDateTime dateArrivee,
        LocalDateTime dateDepart,
        Long lieuId
) {}