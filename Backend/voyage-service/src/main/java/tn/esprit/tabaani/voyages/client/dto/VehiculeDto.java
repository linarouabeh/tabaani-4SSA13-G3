package tn.esprit.tabaani.voyages.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** Copie locale d'un vehicule (microservice Location voitures). */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VehiculeDto {
    private Long id;
    @JsonAlias("model")
    private String modele;
    @JsonAlias("bodyType")
    private String type;            // CITADINE, 4X4, MINIBUS, BUS
    @JsonAlias("seatingCapacity")
    private Integer nombrePlaces;
    @JsonAlias("pricePerDay")
    private BigDecimal prixParJour;
    private Boolean disponible;
    private boolean demo;

    /** Location voitures renvoie "status" (DISPONIBLE, LOUE, ...) et non "disponible". */
    public void setStatus(String status) { this.disponible = "DISPONIBLE".equals(status); }

    public int placesOuDefaut()          { return nombrePlaces != null && nombrePlaces > 0 ? nombrePlaces : 4; }
    public BigDecimal prixOuDefaut()     { return prixParJour != null ? prixParJour : BigDecimal.valueOf(100); }
    public boolean estDisponible()       { return disponible == null || disponible; }
    public String typeNormalise() {
        if (type == null) return "CITADINE";
        String t = type.toUpperCase();
        return t.equals("SUV") ? "4X4" : t;
    }
}
