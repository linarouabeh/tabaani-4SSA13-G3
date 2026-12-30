package tn.esprit.awd.vehiclerental.messaging;

/** Événement métier destiné aux notifications (publié après commit, sans jeton). */
public record DomainEvent(String routingKey, Long reservationId, Long customerId) {}
