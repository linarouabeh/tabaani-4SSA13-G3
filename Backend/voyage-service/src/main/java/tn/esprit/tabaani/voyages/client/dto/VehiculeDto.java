package tn.esprit.tabaani.voyages.client.dto;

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
    private String modele;
    private String type;            // CITADINE, 4X4, MINIBUS, BUS
    private Integer nombrePlaces;
    private BigDecimal prixParJour;
    private Boolean disponible;
    private boolean demo;

    public int placesOuDefaut()          { return nombrePlaces != null && nombrePlaces > 0 ? nombrePlaces : 4; }
    public BigDecimal prixOuDefaut()     { return prixParJour != null ? prixParJour : BigDecimal.valueOf(100); }
    public boolean estDisponible()       { return disponible == null || disponible; }
    public String typeNormalise()        { return type != null ? type.toUpperCase() : "CITADINE"; }
}
