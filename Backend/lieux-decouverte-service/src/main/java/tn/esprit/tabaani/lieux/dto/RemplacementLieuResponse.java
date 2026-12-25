package tn.esprit.tabaani.lieux.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * F4 - Résultat de la recherche
 * d'un lieu de remplacement.
 */
public record RemplacementLieuResponse(

        Long voyageId,

        Long lieuInitialId,

        String nomLieuInitial,

        boolean lieuFerme,

        boolean remplacementTrouve,

        LocalDateTime debutCreneau,

        LocalDateTime finCreneau,

        long minutesDisponibles,

        int nombreAlternatives,

        AlternativeLieuDto meilleureAlternative,

        List<AlternativeLieuDto> alternatives,

        String message

) {}