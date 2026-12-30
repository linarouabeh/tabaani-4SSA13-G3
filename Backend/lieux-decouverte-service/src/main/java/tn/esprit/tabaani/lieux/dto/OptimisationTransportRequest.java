package tn.esprit.tabaani.lieux.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OptimisationTransportRequest(

        @NotBlank(message = "La ville de départ est obligatoire")
        String villeDepart,

        @NotBlank(message = "La ville de destination est obligatoire")
        String villeDestination,

        @NotNull
        @Positive(message = "Le nombre de personnes doit être positif")
        @Max(value = 50, message = "Le groupe ne peut pas dépasser 50 personnes")
        Integer nombrePersonnes,

        @NotNull
        @Future(message = "Le départ doit être dans le futur")
        LocalDateTime departMin,

        @NotNull
        LocalDateTime arriveeMax,

        @NotNull
        LocalDateTime retourLocation,

        @NotNull
        @Positive(message = "La durée du trajet doit être positive")
        Integer dureeTrajetVoitureMinutes,

        @NotNull
        @PositiveOrZero(message = "Le budget ne peut pas être négatif")
        BigDecimal budget,

        @NotNull
        @PositiveOrZero(message = "Le nombre de conducteurs ne peut pas être négatif")
        Integer nombreConducteursDisponibles,

        @NotNull(message = "La préférence est obligatoire")
        PreferenceTransport preference,

        @NotNull(message = "L'autorisation de séparation est obligatoire")
        Boolean autoriserSeparationGroupe

) {

    @AssertTrue(message = "Les horaires sont incohérents")
    public boolean isHorairesValides() {

        if (departMin == null
                || arriveeMax == null
                || retourLocation == null) {
            return true;
        }

        return departMin.isBefore(arriveeMax)
                && retourLocation.isAfter(arriveeMax);
    }

    @AssertTrue(message = "Le nombre de conducteurs dépasse le groupe")
    public boolean isNombreConducteursValide() {

        if (nombrePersonnes == null
                || nombreConducteursDisponibles == null) {
            return true;
        }

        return nombreConducteursDisponibles <= nombrePersonnes;
    }
}