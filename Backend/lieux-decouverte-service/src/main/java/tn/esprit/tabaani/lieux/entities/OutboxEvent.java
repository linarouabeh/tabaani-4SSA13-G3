package tn.esprit.tabaani.lieux.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "outbox_event",
        indexes = {
                @Index(
                        name = "idx_outbox_pending",
                        columnList = "published_at,next_attempt_at"
                )
        }
)
public class OutboxEvent {

    @Id
    @Column(length = 100)
    private String eventId;

    @Column(nullable = false, length = 100)
    private String typeEvenement;

    @Column(nullable = false, length = 150)
    private String routingKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(length = 1000)
    private String lastError;

    @Version
    private Long version;

    protected OutboxEvent() {
    }

    public OutboxEvent(
            String eventId,
            String typeEvenement,
            String routingKey,
            String payload
    ) {
        this.eventId = eventId;
        this.typeEvenement = typeEvenement;
        this.routingKey = routingKey;
        this.payload = payload;
        this.createdAt = LocalDateTime.now();
        this.nextAttemptAt = this.createdAt;
        this.attempts = 0;
    }

    public void marquerPublie() {
        this.publishedAt = LocalDateTime.now();
        this.attempts++;
        this.lastError = null;
    }

    public void enregistrerEchec(String erreur) {

        this.attempts++;

        long delaiSecondes = Math.min(
                300L,
                5L * (1L << Math.min(attempts - 1, 6))
        );

        this.nextAttemptAt =
                LocalDateTime.now().plusSeconds(delaiSecondes);

        this.lastError = erreur == null
                ? "Erreur inconnue"
                : erreur.substring(
                0,
                Math.min(erreur.length(), 1000)
        );
    }

    public boolean estPublie() {
        return publishedAt != null;
    }

    public String getEventId() {
        return eventId;
    }

    public String getTypeEvenement() {
        return typeEvenement;
    }

    public String getRoutingKey() {
        return routingKey;
    }

    public String getPayload() {
        return payload;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public LocalDateTime getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Long getVersion() {
        return version;
    }
}