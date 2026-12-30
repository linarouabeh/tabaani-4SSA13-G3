package tn.esprit.tabaani.voyages.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Copie locale d'un materiel (microservice Marketplace). */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class MaterielDto {
    private Long id;
    private String nom;
    private String terrain;            // ex: "DESERT,MONTAGNE" ou "TOUS"
    private BigDecimal prix;           // prix de location pour le voyage
    private Integer stock;
    private Integer personnesParUnite; // 1 = un par personne, 2 = une tente pour 2...
    private boolean demo;

    public BigDecimal prixOuDefaut()   { return prix != null ? prix : BigDecimal.ZERO; }
    public int personnesParUniteOuDefaut() { return personnesParUnite != null && personnesParUnite > 0 ? personnesParUnite : 1; }

    /** Le materiel convient-il a ce type de terrain ? */
    public boolean convientPour(String terrainLieu) {
        if (terrain == null) return false;
        String t = terrain.toUpperCase();
        return t.contains("TOUS") || t.contains(terrainLieu.toUpperCase());
    }
}
