package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;

/**
 * F7 - Événement d'annulation d'un covoiturage.
 *
 * Producteur : Covoiturage
 * Consommateur : Lieux et Découverte
 * Broker : RabbitMQ
 */
public record TrajetAnnuleEvent(

        String eventId,

        String typeEvenement,

        Long trajetId,

        String motif,

        LocalDateTime datePublication

) {
}