package tn.esprit.tabaani.lieux.dto;

public record LieuSupprimeEvent(

        String eventId,

        String typeEvenement,

        Long lieuId,

        String nomLieu

) {
}