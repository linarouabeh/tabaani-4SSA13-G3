
package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;

/**
 * F5 - Événement de signalement d'une photo.
 *
 * Producteur : Réclamations
 * Consommateur : Lieux et Découverte
 * Broker : RabbitMQ
 */
public record PhotoSignaleeEvent(

        String eventId,

        String typeEvenement,

        Long reclamationId,

        Long photoId,

        String motif,

        LocalDateTime dateSignalement

) {
}
