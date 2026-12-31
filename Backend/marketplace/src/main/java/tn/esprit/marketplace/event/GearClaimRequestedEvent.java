package tn.esprit.marketplace.event;

import java.math.BigDecimal;

// Publié par Marketplace pour Réclamation : gear.claim.requested
// (matériel rendu abîmé ou perdu, le propriétaire conteste la caution)
public record GearClaimRequestedEvent(Long reservationId, Long gearId, String gearName, Long ownerId,
                                      Long renterId, Long tripId, String claimType, String description,
                                      BigDecimal depositAmount, BigDecimal estimatedAmount, long lateDays) {}
