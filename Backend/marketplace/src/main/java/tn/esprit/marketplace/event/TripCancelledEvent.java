package tn.esprit.marketplace.event;

// Publié par Voyages et sorties : trip.cancelled
public record TripCancelledEvent(Long tripId, String reason) {}
