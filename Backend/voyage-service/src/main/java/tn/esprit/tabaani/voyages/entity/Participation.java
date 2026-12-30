package tn.esprit.tabaani.voyages.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "participation",
       uniqueConstraints = @UniqueConstraint(columnNames = {"voyage_id", "utilisateurId"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Participation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "voyage_id", nullable = false)
    @JsonIgnore
    private Voyage voyage;

    // Reference vers le microservice Utilisateurs
    @Column(nullable = false)
    private Long utilisateurId;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateInscription;

    /**
     * INSCRIT, CONFIRME, ANNULE
     * + EN_ATTENTE (F5 liste d'attente), EXPIRE (F5 paiement non recu)
     * + REMBOURSEMENT_EN_ATTENTE, REMBOURSE (F7 saga d'annulation)
     */
    @Column(nullable = false)
    private String statut;

    // F5 : delai pour payer apres une promotion depuis la liste d'attente
    private LocalDateTime dateLimitePaiement;

    // F6 / F7 : montant deja paye par le participant
    @Column(precision = 10, scale = 2)
    private BigDecimal montantPaye;

    // F7 : remboursement confirme par Paiements
    private Boolean rembourse;

    public void inscrire() {
        this.statut = "INSCRIT";
    }

    public void annulerParticipation() {
        this.statut = "ANNULE";
    }
}
