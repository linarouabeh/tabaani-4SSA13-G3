
package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "dossier_moderation")
public class DossierModeration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "photo_id",
            nullable = false,
            unique = true
    )
    private Photo photo;

    @Column(nullable = false)
    private int nombreSignalements = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutModeration statut =
            StatutModeration.EN_ATTENTE;

    @Column(nullable = false)
    private LocalDateTime dateCreation;

    @Column(nullable = false)
    private LocalDateTime dateDernierSignalement;

    @Version
    private Long version;

    public DossierModeration() {
    }

    public DossierModeration(
            Photo photo,
            LocalDateTime dateCreation
    ) {
        this.photo = photo;
        this.dateCreation = dateCreation;
        this.dateDernierSignalement = dateCreation;
        this.nombreSignalements = 0;
        this.statut = StatutModeration.EN_ATTENTE;
    }

    public Long getId() {
        return id;
    }

    public Photo getPhoto() {
        return photo;
    }

    public void setPhoto(Photo photo) {
        this.photo = photo;
    }

    public int getNombreSignalements() {
        return nombreSignalements;
    }

    public void setNombreSignalements(
            int nombreSignalements
    ) {
        this.nombreSignalements = nombreSignalements;
    }

    public StatutModeration getStatut() {
        return statut;
    }

    public void setStatut(StatutModeration statut) {
        this.statut = statut;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(
            LocalDateTime dateCreation
    ) {
        this.dateCreation = dateCreation;
    }

    public LocalDateTime getDateDernierSignalement() {
        return dateDernierSignalement;
    }

    public void setDateDernierSignalement(
            LocalDateTime dateDernierSignalement
    ) {
        this.dateDernierSignalement =
                dateDernierSignalement;
    }

    public Long getVersion() {
        return version;
    }
}
