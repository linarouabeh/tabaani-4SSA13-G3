package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "trajet_annule")
public class TrajetAnnule {

    @Id
    private Long trajetId;

    @Column(nullable = false, unique = true)
    private String eventId;

    private String motif;

    @Column(nullable = false)
    private LocalDateTime datePublication;

    public TrajetAnnule() {
    }

    public TrajetAnnule(
            Long trajetId,
            String eventId,
            String motif,
            LocalDateTime datePublication
    ) {
        this.trajetId = trajetId;
        this.eventId = eventId;
        this.motif = motif;
        this.datePublication = datePublication;
    }

    public Long getTrajetId() {
        return trajetId;
    }

    public String getEventId() {
        return eventId;
    }

    public String getMotif() {
        return motif;
    }

    public LocalDateTime getDatePublication() {
        return datePublication;
    }
}