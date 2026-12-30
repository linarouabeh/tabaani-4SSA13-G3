package tn.esprit.tabaani.voyages.messaging;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Evenements echanges sur l'exchange RabbitMQ "tabaani.events" (format JSON).
 * Routing keys dans {@link tn.esprit.tabaani.voyages.config.RabbitMQConfig}.
 */
public final class Evenements {

    private Evenements() {}

    // ----- Publies par Voyages -----

    /** F5 : un inscrit de la liste d'attente recoit une place et doit payer avant la date limite. */
    public record ParticipationPromue(Long voyageId, Long participationId, Long utilisateurId,
                                      BigDecimal montant, LocalDateTime dateLimitePaiement) {}

    /** F6 : le prix par personne a baisse -> Paiements rembourse la difference. */
    public record VoyagePrixReduit(Long voyageId, BigDecimal ancienPrix, BigDecimal nouveauPrix,
                                   int participantsConfirmes, List<RemboursementDemande> remboursements) {}

    /** F7 : le voyage est annule -> Paiements rembourse, Covoiturage annule les trajets. */
    public record VoyageAnnule(Long voyageId, String titre, List<RemboursementDemande> remboursements) {}

    /** F7 : tout le monde a ete rembourse, la saga est terminee. */
    public record VoyageCloture(Long voyageId, int participantsRembourses) {}

    public record RemboursementDemande(Long participationId, Long utilisateurId, BigDecimal montant) {}

    // ----- Recus par Voyages (publies par Paiements) -----

    /** F5 : le participant promu n'a pas paye a temps. */
    public record PaiementExpire(Long voyageId, Long participationId) {}

    /** F7 : Paiements confirme qu'un participant a ete rembourse. */
    public record RemboursementEffectue(Long voyageId, Long participationId) {}
}
