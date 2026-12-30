package tn.esprit.tabaani.voyages.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Copie locale d'un Lieu (microservice Lieux & Decouverte).
 * ignoreUnknown = true : si Lieux renvoie des champs en plus, on les ignore.
 * Les champs absents dans Lieux restent null et des valeurs par defaut sont utilisees.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LieuDto {
    private Long id;
    private String nom;
    private String description;
    private String adresse;
    private Double latitude;
    private Double longitude;
    private CategorieDto categorie;

    // Champs utilises par les fonctionnalites (peut-etre absents dans Lieux)
    private String region;
    private LocalTime heureOuverture;
    private LocalTime heureFermeture;
    private Integer dureeVisiteMinutes;
    private BigDecimal prixEntree;

    // true = donnee de demonstration (Lieux indisponible, fallback utilise)
    private boolean demo;

    public LocalTime ouvertureOuDefaut() { return heureOuverture != null ? heureOuverture : LocalTime.of(8, 0); }
    public LocalTime fermetureOuDefaut() { return heureFermeture != null ? heureFermeture : LocalTime.of(18, 0); }
    public int dureeOuDefaut()           { return dureeVisiteMinutes != null ? dureeVisiteMinutes : 90; }
    public BigDecimal prixOuDefaut()     { return prixEntree != null ? prixEntree : BigDecimal.ZERO; }
    public String categorieNom()         { return categorie != null && categorie.getNom() != null ? categorie.getNom().toUpperCase() : "AUTRE"; }
}