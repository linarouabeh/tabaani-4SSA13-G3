package tn.esprit.awd.vehiclerental.client;

import feign.FeignException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.awd.vehiclerental.exception.ConflictException;
import tn.esprit.awd.vehiclerental.exception.ServiceUnavailableException;

@Component
@ConditionalOnProperty(name = "tabaani.integration.enabled", havingValue = "true")
class FeignPaymentGateway implements PaymentGateway {

    private final PaymentClient payments;

    FeignPaymentGateway(PaymentClient payments) { this.payments = payments; }

    @Override
    public PaymentClient.PaymentDto findByReservation(Long reservationId) {
        try {
            return payments.byReservation(reservationId);
        } catch (FeignException.NotFound e) {
            return null;
        } catch (FeignException e) {
            throw new ServiceUnavailableException("PAYMENT-SERVICE error (" + e.status() + ")");
        } catch (RuntimeException e) {
            if (e instanceof ServiceUnavailableException s) throw s;
            throw new ServiceUnavailableException("PAYMENT-SERVICE is unavailable");
        }
    }

    @Override
    public void assertDepositSucceeded(Long reservationId) {
        PaymentClient.PaymentDto p = findByReservation(reservationId);
        if (p == null)
            throw new ConflictException("No deposit payment found for reservation " + reservationId);
        if (!"SUCCEEDED".equalsIgnoreCase(p.status()))
            throw new ConflictException("Deposit for reservation " + reservationId + " is not SUCCEEDED (status=" + p.status() + ")");
    }
}
