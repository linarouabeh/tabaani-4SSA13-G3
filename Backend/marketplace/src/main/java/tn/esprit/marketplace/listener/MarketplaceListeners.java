package tn.esprit.marketplace.listener;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.marketplace.config.RabbitConfig;
import tn.esprit.marketplace.event.ClaimResolvedEvent;
import tn.esprit.marketplace.event.PaymentEvent;
import tn.esprit.marketplace.event.TripCancelledEvent;
import tn.esprit.marketplace.service.ReservationCore;
import tn.esprit.marketplace.service.ReservationService;

@Component
public class MarketplaceListeners {
    private final ReservationCore core;
    private final ReservationService reservationService;

    public MarketplaceListeners(ReservationCore core, ReservationService reservationService) {
        this.core = core;
        this.reservationService = reservationService;
    }

    // ASYNC 1 (Paiements et forfaits) : résultat du paiement -> confirme ou annule la réservation
    @RabbitListener(queues = RabbitConfig.PAYMENT_QUEUE)
    public void onPayment(PaymentEvent e) {
        if (!"GEAR_RESERVATION".equals(e.referenceType())) return;   // paiement d'un autre service
        if ("COMPLETED".equalsIgnoreCase(e.status())) {
            core.confirmPayment(e.referenceId(), e.paymentId());
        } else {
            core.cancel(e.referenceId(), "PAYMENT_FAILED");
        }
    }

    // ASYNC 2 (Voyages et sorties) : voyage annulé -> annule toutes les locations liées et libère les dates
    @RabbitListener(queues = RabbitConfig.TRIP_QUEUE)
    public void onTripCancelled(TripCancelledEvent e) {
        core.cancelByTrip(e.tripId(), "TRIP_CANCELLED");
    }

    // ASYNC 3 (Réclamation) : décision d'une réclamation -> règle la caution (via Paiements)
    @RabbitListener(queues = RabbitConfig.CLAIM_QUEUE)
    public void onClaimResolved(ClaimResolvedEvent e) {
        if (!"GEAR_RESERVATION".equals(e.referenceType())) return;   // réclamation d'un autre service
        reservationService.settleAfterClaim(e.referenceId(), e.ownerAmount());
    }
}
