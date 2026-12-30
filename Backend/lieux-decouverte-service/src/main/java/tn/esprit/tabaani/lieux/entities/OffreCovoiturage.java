
package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import tn.esprit.tabaani.lieux.dto.TrajetEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "offre_covoiturage",
        indexes = {
                @Index(
                        name = "idx_offre_recherche",
                        columnList = "depart,destination,offre_disponible,date_depart"
                )
        }
)
public class OffreCovoiturage {

    @Id
    @Column(name = "trajet_id")
    private Long trajetId;

    @Column(nullable = false)
    private String depart;

    @Column(nullable = false)
    private String destination;

    @Column(name = "date_depart", nullable = false)
    private LocalDateTime dateDepart;

    @Column(name = "date_arrivee_estimee")
    private LocalDateTime dateArriveeEstimee;

    @Column(nullable = false)
    private Integer placesDisponibles;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prixParPlace;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TrajetEvent.Statut statut;

    @Column(name = "offre_disponible", nullable = false)
    private boolean offreDisponible;

    @Column(length = 50)
    private String motifIndisponibilite;

    @Column(nullable = false)
    private boolean supprime;

    @Column(nullable = false)
    private UUID dernierEventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TrajetEvent.Type dernierTypeEvenement;

    @Column(nullable = false)
    private Instant dateEvenement;

    @Column(nullable = false)
    private Integer versionContrat;

    @Column(nullable = false)
    private Long derniereVersion;

    @Column(nullable = false)
    private Instant dateSynchronisation;

    @Version
    private Long versionTechnique;

    protected OffreCovoiturage() {
    }

    public OffreCovoiturage(TrajetEvent event) {
        this.trajetId = event.trajetId();
        actualiser(event);
    }

    public void actualiser(TrajetEvent event) {

        if (!this.trajetId.equals(event.trajetId())) {
            throw new IllegalArgumentException(
                    "Le trajet de l'événement ne correspond pas à l'offre."
            );
        }

        if (derniereVersion != null
                && event.version() <= derniereVersion) {
            return;
        }

        this.depart = event.depart();
        this.destination = event.destination();
        this.dateDepart = event.dateDepart();
        this.dateArriveeEstimee = event.dateArriveeEstimee();
        this.placesDisponibles = event.placesDisponibles();
        this.prixParPlace = event.prixParPlace();
        this.statut = event.statut();

        this.supprime =
                event.eventType() == TrajetEvent.Type.TRAJET_SUPPRIME;

        this.offreDisponible =
                Boolean.TRUE.equals(event.offreDisponible())
                        && !this.supprime
                        && event.statut() == TrajetEvent.Statut.PROGRAMME
                        && event.eventType() != TrajetEvent.Type.TRAJET_ANNULE;

        this.motifIndisponibilite = this.supprime
                ? "SUPPRIME"
                : event.motifIndisponibilite();

        this.dernierEventId = event.eventId();
        this.dernierTypeEvenement = event.eventType();
        this.dateEvenement = event.dateEvenement();
        this.versionContrat = event.versionContrat();
        this.derniereVersion = event.version();
        this.dateSynchronisation = Instant.now();
    }

    public Long getTrajetId() {
        return trajetId;
    }

    public String getDepart() {
        return depart;
    }

    public String getDestination() {
        return destination;
    }

    public LocalDateTime getDateDepart() {
        return dateDepart;
    }

    public LocalDateTime getDateArriveeEstimee() {
        return dateArriveeEstimee;
    }

    public Integer getPlacesDisponibles() {
        return placesDisponibles;
    }

    public BigDecimal getPrixParPlace() {
        return prixParPlace;
    }

    public TrajetEvent.Statut getStatut() {
        return statut;
    }

    public boolean isOffreDisponible() {
        return offreDisponible;
    }

    public String getMotifIndisponibilite() {
        return motifIndisponibilite;
    }

    public boolean isSupprime() {
        return supprime;
    }

    public UUID getDernierEventId() {
        return dernierEventId;
    }

    public TrajetEvent.Type getDernierTypeEvenement() {
        return dernierTypeEvenement;
    }

    public Instant getDateEvenement() {
        return dateEvenement;
    }

    public Integer getVersionContrat() {
        return versionContrat;
    }

    public Long getDerniereVersion() {
        return derniereVersion;
    }

    public Instant getDateSynchronisation() {
        return dateSynchronisation;
    }

    public Long getVersionTechnique() {
        return versionTechnique;
    }
}
