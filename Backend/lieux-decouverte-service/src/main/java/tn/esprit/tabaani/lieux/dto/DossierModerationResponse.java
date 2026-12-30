
package tn.esprit.tabaani.lieux.dto;

import tn.esprit.tabaani.lieux.entities.StatutModeration;

import java.time.LocalDateTime;
import java.util.List;

public record DossierModerationResponse(

        Long id,

        Long photoId,

        Long lieuId,

        String urlPhoto,

        int nombreSignalements,

        StatutModeration statut,

        LocalDateTime dateCreation,

        LocalDateTime dateDernierSignalement,

        List<SignalementDto> signalements

) {

    public record SignalementDto(

            String eventId,

            Long reclamationId,

            String motif,

            LocalDateTime dateSignalement

    ) {
    }
}
