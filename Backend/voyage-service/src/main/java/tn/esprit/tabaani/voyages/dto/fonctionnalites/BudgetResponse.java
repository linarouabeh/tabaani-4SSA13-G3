package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.math.BigDecimal;

/** F3 - Simulation de budget et prix juste. */
public record BudgetResponse(
        Long voyageId,
        int participants,
        int nombrePlaces,
        BigDecimal coutVehicules,          // cout fixe (partage)
        BigDecimal coutMateriel,
        BigDecimal coutEntrees,
        BigDecimal coutTotal,
        BigDecimal coutVariableParPersonne,
        BigDecimal prixActuel,
        BigDecimal prixJusteParPersonne,
        Integer seuilRentabilite,          // nb minimum de participants (null = jamais rentable)
        BigDecimal beneficeEstime,
        String verdict,                    // RENTABLE | PRIX_TROP_BAS | PAS_ASSEZ_DE_PARTICIPANTS
        String explication,
        boolean donneesDemo
) {}
