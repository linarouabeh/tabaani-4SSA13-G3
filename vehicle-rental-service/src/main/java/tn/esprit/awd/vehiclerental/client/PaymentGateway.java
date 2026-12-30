package tn.esprit.awd.vehiclerental.client;

/** Accès au statut de caution (PAYMENT-SERVICE). */
public interface PaymentGateway {

    /** Retourne le paiement de caution, ou null si inconnu / MS autonome. */
    PaymentClient.PaymentDto findByReservation(Long reservationId);

    /** Exige une caution SUCCEEDED ; sinon 409 / 503. */
    void assertDepositSucceeded(Long reservationId);
}
