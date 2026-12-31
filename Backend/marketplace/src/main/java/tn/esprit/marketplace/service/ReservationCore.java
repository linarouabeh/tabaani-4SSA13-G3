package tn.esprit.marketplace.service;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.config.RabbitConfig;
import tn.esprit.marketplace.entity.*;
import tn.esprit.marketplace.event.GearReservationEvent;
import tn.esprit.marketplace.repository.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/** Règles métier locales (transactionnelles) utilisées par l'API REST et par les listeners RabbitMQ. */
@Service
public class ReservationCore {
    private final GearReservationRepository reservationRepo;
    private final GearItemRepository gearRepo;
    private final GearAvailabilityRepository availabilityRepo;
    private final RabbitTemplate rabbit;

    public ReservationCore(GearReservationRepository reservationRepo, GearItemRepository gearRepo,
                           GearAvailabilityRepository availabilityRepo, RabbitTemplate rabbit) {
        this.reservationRepo = reservationRepo;
        this.gearRepo = gearRepo;
        this.availabilityRepo = availabilityRepo;
        this.rabbit = rabbit;
    }

    public void publish(String routingKey, Object payload) {
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, routingKey, payload);
    }

    public GearReservationEvent eventOf(GearReservation r, String reason) {
        GearItem g = r.getGear();
        return new GearReservationEvent(r.getId(), g.getId(), g.getName(), g.getOwnerId(), r.getRenterId(),
                r.getTripId(), r.getStatus(), r.getStartDate(), r.getEndDate(), reason);
    }

    /** Vérifie la disponibilité (avec verrou), calcule les montants et crée la réservation PENDING. Idempotent par sagaId. */
    @Transactional
    public GearReservation reserve(Long gearId, Long renterId, Long tripId,
                                   LocalDate start, LocalDate end, String sagaId) {
        if (sagaId != null) {
            Optional<GearReservation> existing = reservationRepo.findBySagaId(sagaId);
            if (existing.isPresent()) return existing.get();
        }
        if (gearId == null || renterId == null || start == null || end == null
                || end.isBefore(start) || start.isBefore(LocalDate.now()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates ou paramètres invalides");

        GearItem gear = gearRepo.findByIdForUpdate(gearId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matériel introuvable"));
        if (!"AVAILABLE".equals(gear.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Matériel non disponible");
        if (gear.getOwnerId().equals(renterId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Impossible de louer son propre matériel");
        if (reservationRepo.existsOverlap(gearId, start, end) || availabilityRepo.isBlocked(gearId, start, end))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dates déjà réservées");

        long days = ChronoUnit.DAYS.between(start, end) + 1;
        GearReservation r = new GearReservation();
        r.setGear(gear);
        r.setRenterId(renterId);
        r.setTripId(tripId);
        r.setSagaId(sagaId);
        r.setStartDate(start);
        r.setEndDate(end);
        r.setTotalAmount(gear.getPricePerDay().multiply(BigDecimal.valueOf(days)));
        r.setDepositAmount(gear.getDepositAmount() == null ? BigDecimal.ZERO : gear.getDepositAmount());
        r.setDepositStatus("PENDING");
        r.setStatus("PENDING");
        return reservationRepo.save(r);
    }

    /** Déplace une réservation PENDING sans changer la durée (le montant bloqué reste identique). */
    @Transactional
    public GearReservation changeDates(Long id, LocalDate start, LocalDate end) {
        GearReservation r = reservationRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (!"PENDING".equals(r.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Seule une réservation PENDING est modifiable");
        if (start == null || end == null || end.isBefore(start) || start.isBefore(LocalDate.now())
                || ChronoUnit.DAYS.between(start, end) != ChronoUnit.DAYS.between(r.getStartDate(), r.getEndDate()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates invalides : la durée doit rester la même");
        Long gearId = r.getGear().getId();
        gearRepo.findByIdForUpdate(gearId);
        if (reservationRepo.existsOtherOverlap(gearId, id, start, end) || availabilityRepo.isBlocked(gearId, start, end))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dates déjà réservées");
        r.setStartDate(start);
        r.setEndDate(end);
        return reservationRepo.save(r);
    }

    @Transactional
    public void attachPayment(Long reservationId, Long paymentId) {
        reservationRepo.findById(reservationId).ifPresent(r -> {
            r.setPaymentId(paymentId);
            reservationRepo.save(r);
        });
    }

    /** Paiement réussi : confirme, retient la caution, bloque les dates, publie un événement. */
    @Transactional
    public void confirmPayment(Long reservationId, Long paymentId) {
        reservationRepo.findById(reservationId).ifPresent(r -> {
            if (!"PENDING".equals(r.getStatus())) return;
            r.setStatus("CONFIRMED");
            r.setDepositStatus("HELD");
            if (paymentId != null) r.setPaymentId(paymentId);
            GearAvailability block = new GearAvailability();
            block.setGear(r.getGear());
            block.setStartDate(r.getStartDate());
            block.setEndDate(r.getEndDate());
            block.setAvailable(false);
            availabilityRepo.save(block);
            reservationRepo.save(r);
            publish("gear.reservation.confirmed", eventOf(r, null));
        });
    }

    /** Annule une réservation PENDING/CONFIRMED, libère les dates, publie un événement. */
    @Transactional
    public Optional<GearReservation> cancel(Long reservationId, String reason) {
        return reservationRepo.findById(reservationId).map(r -> {
            if (!List.of("PENDING", "CONFIRMED").contains(r.getStatus())) return r;
            r.setStatus("CANCELLED");
            availabilityRepo.deleteByGear_IdAndStartDateAndEndDate(r.getGear().getId(), r.getStartDate(), r.getEndDate());
            reservationRepo.save(r);
            publish("gear.reservation.cancelled", eventOf(r, reason));
            return r;
        });
    }

    /** Voyage annulé : annule toutes les réservations actives liées au voyage. */
    @Transactional
    public int cancelByTrip(Long tripId, String reason) {
        List<GearReservation> list = reservationRepo.findByTripIdAndStatusIn(tripId, List.of("PENDING", "CONFIRMED"));
        list.forEach(r -> cancel(r.getId(), reason));
        return list.size();
    }

    /** Caution réglée après une réclamation. */
    @Transactional
    public void updateDepositStatus(Long reservationId, String depositStatus) {
        reservationRepo.findById(reservationId).ifPresent(r -> {
            r.setDepositStatus(depositStatus);
            reservationRepo.save(r);
            publish("gear.reservation.settled", eventOf(r, depositStatus));
        });
    }

    @Transactional
    public GearReservation markReturned(Long reservationId, String depositStatus) {
        GearReservation r = reservationRepo.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        r.setStatus("RETURNED");
        r.setDepositStatus(depositStatus);
        r.setReturnedAt(LocalDateTime.now());
        r = reservationRepo.save(r);
        publish("gear.reservation.returned", eventOf(r, null));
        return r;
    }
}
