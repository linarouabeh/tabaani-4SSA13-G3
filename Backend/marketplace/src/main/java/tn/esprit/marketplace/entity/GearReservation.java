package tn.esprit.marketplace.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class GearReservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long renterId;          // vient du service Utilisateurs
    private Long tripId;            // vient du service Voyages (optionnel)
    private String sagaId;          // optionnel (non utilisé pour l'instant)
    private LocalDate startDate;
    private LocalDate endDate;

    // PENDING, CONFIRMED, CANCELLED, RETURNED
    private String status;
    private BigDecimal totalAmount;
    private BigDecimal depositAmount;
    // PENDING, HELD, RELEASED, PARTIALLY_CAPTURED, CAPTURED
    private String depositStatus;
    private Long paymentId;         // vient du service Paiements

    private LocalDateTime createdAt;
    private LocalDateTime returnedAt;

    @ManyToOne
    @JoinColumn(name = "gear_id")
    private GearItem gear;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
