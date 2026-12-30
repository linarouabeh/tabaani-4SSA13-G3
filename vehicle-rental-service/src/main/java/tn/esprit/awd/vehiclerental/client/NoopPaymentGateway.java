package tn.esprit.awd.vehiclerental.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "tabaani.integration.enabled", havingValue = "false", matchIfMissing = true)
class NoopPaymentGateway implements PaymentGateway {
    @Override public PaymentClient.PaymentDto findByReservation(Long reservationId) { return null; }
    @Override public void assertDepositSucceeded(Long reservationId) { /* MS autonome : pas de contrôle distant */ }
}
