package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.math.BigDecimal;
import java.util.List;

/** F2 - Brouillon de voyage genere automatiquement. */
public record SurpriseResponse(
        Long voyageId,
        String titre,
        String region,
        int nombreJours,
        BigDecimal budgetMax,
        BigDecimal prixParPersonne,
        boolean donneesDemo,
        List<JourSurprise> jours
) {
    public record JourSurprise(int jour, List<String> lieux, int minutesVisiteEtTrajet) {}
}
