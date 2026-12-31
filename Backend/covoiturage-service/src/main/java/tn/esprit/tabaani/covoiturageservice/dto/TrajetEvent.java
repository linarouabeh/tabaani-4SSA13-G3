package tn.esprit.tabaani.covoiturageservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record TrajetEvent(UUID eventId, Type eventType, Long trajetId,
                          String depart, String destination, LocalDateTime dateDepart,
                          LocalDateTime dateArriveeEstimee, Integer placesDisponibles,
                          BigDecimal prixParPlace, StatutTrajet statut, boolean offreDisponible,
                          String motifIndisponibilite, Instant dateEvenement,
                          int versionContrat, long version) {

    public enum Type {
        TRAJET_CREE, TRAJET_MODIFIE, DISPONIBILITE_MODIFIEE, TRAJET_ANNULE, TRAJET_SUPPRIME
    }

    public static TrajetEvent creer(Trajet t, Type type, long version) {
        String motif = motif(t, type);
        return new TrajetEvent(UUID.randomUUID(), type, t.getId(), t.getDepart(), t.getDestination(),
                t.getDateDepart(), t.getDateArriveeEstimee(), t.getPlacesDisponibles(),
                t.getPrixParPlace(), t.getStatut(), motif == null, motif, Instant.now(), 1, version);
    }

    private static String motif(Trajet t, Type type) {
        if (type == Type.TRAJET_SUPPRIME) return "SUPPRIME";
        if (t.getStatut() != StatutTrajet.PROGRAMME) return t.getStatut().name();
        if (t.getPlacesDisponibles() <= 0) return "COMPLET";
        if (!t.getDateDepart().isAfter(LocalDateTime.now())) return "DEPART_PASSE";
        if (t.getDateArriveeEstimee() == null) return "ARRIVEE_INCONNUE";
        return null;
    }
}
