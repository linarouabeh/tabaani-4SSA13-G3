package tn.esprit.tabaani.voyages.dto.fonctionnalites;

import java.util.List;

/** F7 - Etat de la saga d'annulation. */
public record SagaStatutResponse(
        Long voyageId,
        String statutVoyage,
        int totalARembourser,
        int rembourses,
        List<Long> participationsEnAttenteDeRemboursement
) {}
