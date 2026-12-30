package tn.esprit.tabaani.lieux.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * F4 - Alternative de remplacement réalisable.
 */
public record AlternativeLieuDto(

        // Informations du lieu
        Long lieuId,

        String nomLieu,

        String adresse,

        String categorie,

        // Informations du covoiturage
        Long trajetId,

        String villeDepart,

        String villeDestination,

        LocalDateTime dateDepart,

        LocalDateTime dateArrivee,

        Integer placesDisponibles,

        BigDecimal prixParPlace,

        BigDecimal coutTotalTransport,

        // Organisation de la visite
        LocalDateTime debutVisite,

        LocalDateTime finVisite,

        LocalDateTime arriveeEtapeSuivante,

        // Critères de classement
        long margeMinutes,

        double distanceLieuInitialKm,

        int nombreTagsCommuns

) {}