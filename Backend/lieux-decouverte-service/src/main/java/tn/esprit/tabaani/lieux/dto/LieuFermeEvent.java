package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;

/**
 * F6 - Événement de fermeture temporaire d'un lieu.
 *
 * Producteur : Lieux et Découverte
 * Consommateur prévu : Voyages
 * Broker : RabbitMQ
 */
public record LieuFermeEvent(

        String eventId,

        String typeEvenement,

        Long fermetureId,

        Long lieuId,

        String nomLieu,

        LocalDateTime dateDebut,

        LocalDateTime dateFin,

        String motif,

        LocalDateTime datePublication

) {
}