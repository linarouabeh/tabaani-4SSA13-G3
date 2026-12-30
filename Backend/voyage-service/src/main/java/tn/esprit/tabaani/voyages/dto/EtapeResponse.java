package tn.esprit.tabaani.voyages.dto;

import java.time.LocalDateTime;
import tn.esprit.tabaani.voyages.entity.Etape;

public record EtapeResponse(
        Long id,
        Long voyageId,
        String nom,
        String description,
        String adresse,
        Integer ordre,
        Long lieuId,
        LocalDateTime dateArrivee,
        LocalDateTime dateDepart
) {

    public static EtapeResponse from(Etape e) {
        return new EtapeResponse(
                e.getId(),
                e.getVoyage().getId(),
                e.getNom(),
                e.getDescription(),
                e.getAdresse(),
                e.getOrdre(),
                e.getLieuId(),
                e.getDateArrivee(),
                e.getDateDepart()
        );
    }
}
