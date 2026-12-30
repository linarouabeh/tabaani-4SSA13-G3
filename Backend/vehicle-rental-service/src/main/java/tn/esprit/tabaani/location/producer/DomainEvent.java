package tn.esprit.tabaani.location.producer;

/** Événement métier destiné aux notifications (publié après commit, sans jeton). */
public record DomainEvent(String routingKey, Long reservationId, String customerSubject) {}
