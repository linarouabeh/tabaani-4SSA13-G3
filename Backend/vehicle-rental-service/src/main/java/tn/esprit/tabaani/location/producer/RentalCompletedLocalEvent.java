package tn.esprit.tabaani.location.producer;

/** Fin de location locale → publication RabbitMQ rental.completed. */
public record RentalCompletedLocalEvent(Long reservationId, Long vehicleId, String customerSubject,
                                        String inspectionResult, boolean hasDamage) {}
