
package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record TrajetEvent(

        UUID eventId,

        Type eventType,

        Long trajetId,

        String depart,

        String destination,

        LocalDateTime dateDepart,

        LocalDateTime dateArriveeEstimee,

        Integer placesDisponibles,

        BigDecimal prixParPlace,

        Statut statut,

        Boolean offreDisponible,

        String motifIndisponibilite,

        Instant dateEvenement,

        Integer versionContrat,

        Long version

) {

    public enum Type {

        TRAJET_CREE,
        TRAJET_MODIFIE,
        DISPONIBILITE_MODIFIEE,
        TRAJET_ANNULE,
        TRAJET_SUPPRIME

    }

    public enum Statut {

        PROGRAMME,
        COMPLET,
        ANNULE,
        TERMINE

    }
}
