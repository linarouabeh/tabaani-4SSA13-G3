
package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "visite_planifiee")
public class VisitePlanifiee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lieu_id", nullable = false)
    private Lieu lieu;

    private Long voyageId;

    private Long etapeId;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime dateDebut;

    @NotNull
    @Column(nullable = false)
    private LocalDateTime dateFin;

    @ElementCollection
    @CollectionTable(
            name = "visite_trajet",
            joinColumns = @JoinColumn(name = "visite_id"),
            indexes = @Index(
                    name = "idx_visite_trajet",
                    columnList = "trajet_id"
            ),
            uniqueConstraints = @UniqueConstraint(
                    columnNames = {"visite_id", "trajet_id"}
            )
    )
    @Column(name = "trajet_id", nullable = false)
    private Set<Long> trajetIds = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutTransport statutTransport =
            StatutTransport.CONFIRME;

    @Version
    private Long version;

    public VisitePlanifiee() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Lieu getLieu() {
        return lieu;
    }

    public void setLieu(Lieu lieu) {
        this.lieu = lieu;
    }

    public Long getVoyageId() {
        return voyageId;
    }

    public void setVoyageId(Long voyageId) {
        this.voyageId = voyageId;
    }

    public Long getEtapeId() {
        return etapeId;
    }

    public void setEtapeId(Long etapeId) {
        this.etapeId = etapeId;
    }

    public LocalDateTime getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDateTime dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDateTime getDateFin() {
        return dateFin;
    }

    public void setDateFin(LocalDateTime dateFin) {
        this.dateFin = dateFin;
    }

    public Set<Long> getTrajetIds() {
        return trajetIds;
    }

    public void setTrajetIds(Set<Long> trajetIds) {
        this.trajetIds = trajetIds;
    }

    public StatutTransport getStatutTransport() {
        return statutTransport;
    }

    public void setStatutTransport(
            StatutTransport statutTransport
    ) {
        this.statutTransport = statutTransport;
    }

    public Long getVersion() {
        return version;
    }
}
