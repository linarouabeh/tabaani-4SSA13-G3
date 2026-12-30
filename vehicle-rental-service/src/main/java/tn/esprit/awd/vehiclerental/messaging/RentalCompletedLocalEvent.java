package tn.esprit.awd.vehiclerental.messaging;

/** Fin de location locale → publication RabbitMQ rental.completed. */
public record RentalCompletedLocalEvent(Long reservationId, Long vehicleId, Long customerId,
                                        String inspectionResult, boolean hasDamage) {}
