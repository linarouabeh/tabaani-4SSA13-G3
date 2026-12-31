package tn.esprit.tabaani.covoiturageservice.entities;

import jakarta.persistence.*;

@Entity
@Table(name = "trajet_outbox")
public class TrajetOutbox {

    // Les écritures d'un même trajet sont sérialisées par le verrou du trajet.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "text")
    private String payload;

    public Long getId() { return id; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
}
