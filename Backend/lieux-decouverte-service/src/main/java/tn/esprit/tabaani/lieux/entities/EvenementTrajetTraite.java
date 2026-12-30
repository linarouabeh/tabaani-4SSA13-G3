
package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import tn.esprit.tabaani.lieux.dto.TrajetEvent;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "evenement_trajet_traite",
        indexes = {
                @Index(
                        name = "idx_evenement_trajet",
                        columnList = "trajet_id,version_evenement"
                )
        }
)
public class EvenementTrajetTraite {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "trajet_id", nullable = false, updatable = false)
    private Long trajetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private TrajetEvent.Type eventType;

    @Column(
            name = "version_evenement",
            nullable = false,
            updatable = false
    )
    private Long versionEvenement;

    @Column(nullable = false, updatable = false)
    private Instant dateEvenement;

    @Column(nullable = false, updatable = false)
    private Instant dateTraitement;

    @Column(nullable = false, updatable = false)
    private boolean applique;

    protected EvenementTrajetTraite() {
    }

    public EvenementTrajetTraite(
            TrajetEvent event,
            boolean applique
    ) {
        this.eventId = event.eventId();
        this.trajetId = event.trajetId();
        this.eventType = event.eventType();
        this.versionEvenement = event.version();
        this.dateEvenement = event.dateEvenement();
        this.dateTraitement = Instant.now();
        this.applique = applique;
    }

    public UUID getEventId() {
        return eventId;
    }

    public Long getTrajetId() {
        return trajetId;
    }

    public TrajetEvent.Type getEventType() {
        return eventType;
    }

    public Long getVersionEvenement() {
        return versionEvenement;
    }

    public Instant getDateEvenement() {
        return dateEvenement;
    }

    public Instant getDateTraitement() {
        return dateTraitement;
    }

    public boolean isApplique() {
        return applique;
    }
}
