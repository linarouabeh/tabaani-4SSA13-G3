package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.math.BigDecimal;
import java.time.LocalDate;

/** F2 - Demande de voyage surprise. */
public record SurpriseRequest(
        String region,
        Integer nombreJours,
        BigDecimal budgetMax,       // budget max par personne (TND)
        Long organisateurId,
        LocalDate dateDepart,       // optionnel (par defaut : dans 7 jours)
        Integer nombrePlaces        // optionnel (par defaut : 10)
) {}
