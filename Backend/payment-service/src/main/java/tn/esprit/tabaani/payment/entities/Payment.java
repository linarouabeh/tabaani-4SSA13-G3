package tn.esprit.tabaani.payment.entities;


import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "deposit_payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    /** Référence logique vers la réservation du MS Location (pas de FK inter-services) */
    @Column(nullable = false, unique = true) private Long reservationId;
    @Column(nullable = false) private String customerSubject;
    @Column(precision = 10, scale = 2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private PaymentStatus status;
    private String failureReason;
    @Column(nullable = false) private LocalDateTime processedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getReservationId() { return reservationId; }
    public void setReservationId(Long v) { this.reservationId = v; }
    public String getCustomerSubject() { return customerSubject; }
    public void setCustomerSubject(String v) { this.customerSubject = v; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal v) { this.amount = v; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus v) { this.status = v; }
    public String getFailureReason() { return failureReason; }
    public void setFailureReason(String v) { this.failureReason = v; }
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime v) { this.processedAt = v; }
}
