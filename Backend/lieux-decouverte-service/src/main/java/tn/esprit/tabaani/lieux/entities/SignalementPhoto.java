
package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "signalement_photo")
public class SignalementPhoto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false, unique = true)
    private Long reclamationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private DossierModeration dossier;

    @Column(length = 2000)
    private String motif;

    @Column(nullable = false)
    private LocalDateTime dateSignalement;

    public SignalementPhoto() {
    }

    public SignalementPhoto(
            String eventId,
            Long reclamationId,
            DossierModeration dossier,
            String motif,
            LocalDateTime dateSignalement
    ) {
        this.eventId = eventId;
        this.reclamationId = reclamationId;
        this.dossier = dossier;
        this.motif = motif;
        this.dateSignalement = dateSignalement;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public Long getReclamationId() {
        return reclamationId;
    }

    public void setReclamationId(Long reclamationId) {
        this.reclamationId = reclamationId;
    }

    public DossierModeration getDossier() {
        return dossier;
    }

    public void setDossier(DossierModeration dossier) {
        this.dossier = dossier;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public LocalDateTime getDateSignalement() {
        return dateSignalement;
    }

    public void setDateSignalement(
            LocalDateTime dateSignalement
    ) {
        this.dateSignalement = dateSignalement;
    }
}
