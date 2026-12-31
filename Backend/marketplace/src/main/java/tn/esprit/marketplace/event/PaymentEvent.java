package tn.esprit.marketplace.event;

// Publié par Paiements : payment.completed / payment.failed
// referenceType doit valoir "GEAR_RESERVATION" pour concerner la marketplace
public record PaymentEvent(Long paymentId, String referenceType, Long referenceId, String status) {}
