package tn.esprit.marketplace.event;

import java.math.BigDecimal;

// Publié par Réclamation : claim.resolved
// ownerAmount = montant de la caution accordé au propriétaire (0 = tout est rendu au locataire)
public record ClaimResolvedEvent(Long claimId, String referenceType, Long referenceId,
                                 String decision, BigDecimal ownerAmount) {}
