package tn.esprit.tabaani.lieux.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * F4 - Demande de remplacement d'un lieu fermé.
 */
public record RemplacementLieuRequest(

        @NotNull(message = "Le voyage est obligatoire")
        @Positive(message = "L'identifiant du voyage doit être positif")
        Long voyageId,

        @NotNull(message = "L'étape précédente est obligatoire")
        @Positive
        Long etapePrecedenteId,

        @NotNull(message = "L'étape concernée est obligatoire")
        @Positive
        Long etapeConcerneeId,

        @NotNull(message = "L'étape suivante est obligatoire")
        @Positive
        Long etapeSuivanteId,

        @NotBlank(message = "La ville de départ est obligatoire")
        String villeDepart,

        @NotNull
        @Positive(message = "Le nombre de personnes doit être positif")
        Integer nombrePersonnes,

        @NotNull
        @Positive(message = "La durée de visite doit être positive")
        Integer dureeVisiteMinutes,

        @NotNull
        @PositiveOrZero(message = "Le budget ne peut pas être négatif")
        BigDecimal budgetTransport,

        @NotEmpty(message = "Les informations d'accès sont obligatoires")
        List<@NotNull @Valid AccesLieu> accesLieux

) {

        // Vérification des trois étapes.

        @AssertTrue(message = "Les trois étapes doivent être distinctes")
        public boolean isEtapesDistinctes() {

                if (etapePrecedenteId == null
                        || etapeConcerneeId == null
                        || etapeSuivanteId == null) {

                        return true;
                }

                return !etapePrecedenteId.equals(etapeConcerneeId)
                        && !etapePrecedenteId.equals(etapeSuivanteId)
                        && !etapeConcerneeId.equals(etapeSuivanteId);
        }

        // Vérification des accès dupliqués.

        @AssertTrue(message = "Chaque lieu doit avoir un seul accès")
        public boolean isAccesUniques() {

                if (accesLieux == null) {
                        return true;
                }

                Set<Long> ids = new HashSet<>();

                for (AccesLieu acces : accesLieux) {

                        if (acces == null || acces.lieuId() == null) {
                                continue;
                        }

                        if (!ids.add(acces.lieuId())) {
                                return false;
                        }
                }

                return true;
        }

        /**
         * Informations de transport propres
         * à chaque lieu de remplacement.
         */
        public record AccesLieu(

                @NotNull
                @Positive(message = "L'identifiant du lieu doit être positif")
                Long lieuId,

                @NotBlank(message = "La ville de destination est obligatoire")
                String villeDestination,

                @NotNull
                @PositiveOrZero(message = "La durée du trajet ne peut pas être négative")
                Integer trajetArriveeVersLieuMinutes,

                @NotNull
                @PositiveOrZero(message = "La durée du trajet suivant ne peut pas être négative")
                Integer trajetVersEtapeSuivanteMinutes

        ) {
        }
}