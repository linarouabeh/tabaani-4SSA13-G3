package tn.esprit.tabaani.location.services;

import tn.esprit.tabaani.location.config.AccessGuard;
import tn.esprit.tabaani.location.producer.DomainEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.location.dto.*;
import tn.esprit.tabaani.location.entities.*;
import tn.esprit.tabaani.location.exceptions.*;
import tn.esprit.tabaani.location.producer.RentalCompletedLocalEvent;
import tn.esprit.tabaani.location.producer.ReservationCancelledEvent;
import tn.esprit.tabaani.location.producer.ReservationRequestedEvent;
import tn.esprit.tabaani.location.repositories.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class RentalService {

    private static final Logger log = LoggerFactory.getLogger(RentalService.class);

    private final VehicleRepository vehicles;
    private final RentalReservationRepository reservations;
    private final VehicleAvailabilityRepository availabilities;
    private final VehicleInspectionRepository inspections;
    private final ApplicationEventPublisher events;
    private final AccessGuard guard;

    public RentalService(VehicleRepository vehicles, RentalReservationRepository reservations,
                         VehicleAvailabilityRepository availabilities, VehicleInspectionRepository inspections,
                         ApplicationEventPublisher events,
                         AccessGuard guard) {
        this.guard = guard;
        this.vehicles = vehicles;
        this.reservations = reservations;
        this.availabilities = availabilities;
        this.inspections = inspections;
        this.events = events;
    }

    /** Crée la réservation puis (si activé) publie deposit.requested. */
    public ReservationResponse create(ReservationRequest r) {
        Vehicle v = vehicles.lockById(r.vehicleId())
                .orElseThrow(() -> new ResourceNotFoundException("Vehicle with id " + r.vehicleId() + " not found"));
        if (!r.returnDateTime().isAfter(r.pickupDateTime()))
            throw new BadRequestException("returnDateTime must be after pickupDateTime");
        if (v.getStatus() != VehicleStatus.DISPONIBLE && v.getStatus() != VehicleStatus.LOUE)
            throw new ConflictException("Vehicle " + v.getId() + " is not available (" + v.getStatus() + ")");
        if (availabilities.existsBlockedOverlap(v.getId(), r.pickupDateTime().toLocalDate(), r.returnDateTime().toLocalDate()))
            throw new ConflictException("Vehicle " + v.getId() + " is blocked by its owner on these dates");
        if (reservations.existsOverlap(v.getId(), VehicleService.ACTIVE, r.pickupDateTime(), r.returnDateTime()))
            throw new ConflictException("Vehicle " + v.getId() + " is already reserved on these dates");

        RentalReservation res = new RentalReservation();
        res.setVehicle(v);
        res.setCustomerId(r.customerId());
        res.setCustomerSubject(guard.currentSubject());
        res.setPickupDateTime(r.pickupDateTime());
        res.setReturnDateTime(r.returnDateTime());
        res.setTotalAmount(VehicleService.price(v, r.pickupDateTime(), r.returnDateTime()));
        res.setDepositAmount(v.getDepositAmount());
        res.setStatus(ReservationStatus.EN_ATTENTE_CAUTION);
        RentalReservation saved = reservations.save(res);
        events.publishEvent(new ReservationRequestedEvent(saved.getId(), saved.getCustomerSubject(), saved.getDepositAmount()));
        return ReservationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ReservationResponse get(Long id) {
        RentalReservation res = find(id);
        guard.check(res.getCustomerSubject(), true);
        return ReservationResponse.from(res);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> list(Long customerId) {
        String own = guard.ownerRestriction(true);
        List<RentalReservation> l = own != null ? reservations.findByCustomerSubject(own)
                : customerId != null ? reservations.findByCustomerId(customerId) : reservations.findAll();
        return l.stream().map(ReservationResponse::from).toList();
    }

    /** Dossier avant remise des clés : réservation et éligibilité. */
    @Transactional(readOnly = true)
    public DossierResponse dossier(Long id) {
        RentalReservation res = find(id);
        guard.check(res.getCustomerSubject(), true);
        String eligibility = res.getStatus() == ReservationStatus.CONFIRMEE ? "READY_FOR_HANDOVER" : "NOT_READY_STATUS";
        return new DossierResponse(ReservationResponse.from(res), eligibility);
    }

    /** CHECK_IN d'une réservation CONFIRMEE → EN_COURS. */
    public InspectionResponse handover(Long id, HandoverRequest r) {
        RentalReservation res = find(id);
        if (res.getStatus() != ReservationStatus.CONFIRMEE)
            throw new ConflictException("Handover requires CONFIRMEE reservation (current: " + res.getStatus() + ")");

        if (inspections.existsByReservationIdAndInspectionType(id, InspectionType.CHECK_IN))
            throw new ConflictException("A CHECK_IN inspection already exists for reservation " + id);

        VehicleInspection i = new VehicleInspection();
        i.setReservation(res);
        i.setInspectionType(InspectionType.CHECK_IN);
        i.setOdometerReading(r.odometerReading());
        i.setObservations(r.observations());
        i.setInspectionResult(r.inspectionResult());
        i.setInspectedAt(LocalDateTime.now());
        res.setStatus(ReservationStatus.EN_COURS);
        res.getVehicle().setStatus(VehicleStatus.LOUE);
        events.publishEvent(new DomainEvent("rental.started", id, res.getCustomerSubject()));
        return InspectionResponse.from(inspections.save(i));
    }

    public ReservationResponse confirm(Long id) {
        RentalReservation res = find(id);
        if (res.getStatus() != ReservationStatus.EN_ATTENTE_CAUTION)
            throw new ConflictException("Reservation " + id + " cannot be confirmed from status " + res.getStatus());
        res.setStatus(ReservationStatus.CONFIRMEE);
        events.publishEvent(new DomainEvent("reservation.confirmed", id, res.getCustomerSubject()));
        return ReservationResponse.from(res);
    }

    /** Async 2 : résultat caution. Idempotent. */
    /** Retourne la réservation à rembourser si la caution arrive après une annulation. */
    public java.util.Optional<ReservationCancelledEvent> onDepositResult(Long id, boolean succeeded) {
        RentalReservation res = reservations.findById(id).orElse(null);
        if (res == null) return java.util.Optional.empty();
        if (res.getStatus() == ReservationStatus.EN_ATTENTE_CAUTION)
            res.setStatus(succeeded ? ReservationStatus.CONFIRMEE : ReservationStatus.ANNULEE);
        else if (res.getStatus() == ReservationStatus.ANNULEE && succeeded)
            return java.util.Optional.of(new ReservationCancelledEvent(id, res.getCustomerSubject(), res.getDepositAmount()));
        return java.util.Optional.empty();
    }

    /** Async 3 : confirmation refund reçue (log métier / traçabilité). */
    public void onDepositRefunded(Long id) {
        reservations.findById(id).ifPresent(res ->
                log.info("Deposit refunded for reservation {} (status={})", id, res.getStatus()));
    }

    /** Annulation + Async 3 : deposit.refund.requested si CONFIRMEE. */
    public ReservationResponse cancel(Long id) {
        RentalReservation res = find(id);
        guard.check(res.getCustomerSubject(), false);
        if (res.getStatus() == ReservationStatus.TERMINEE || res.getStatus() == ReservationStatus.ANNULEE
                || res.getStatus() == ReservationStatus.EN_COURS)
            throw new ConflictException("Reservation " + id + " cannot be cancelled from status " + res.getStatus());

        boolean wasConfirmed = res.getStatus() == ReservationStatus.CONFIRMEE;
        res.setStatus(ReservationStatus.ANNULEE);
        events.publishEvent(new DomainEvent("reservation.cancelled", id, res.getCustomerSubject()));
        if (wasConfirmed) {
            events.publishEvent(new ReservationCancelledEvent(res.getId(), res.getCustomerSubject(), res.getDepositAmount()));
        }
        return ReservationResponse.from(res);
    }

    /** CHECK_IN / CHECK_OUT ; au CHECK_OUT publie rental.completed (async bonus). */
    public InspectionResponse inspect(Long id, InspectionRequest r) {
        RentalReservation res = find(id);
        if (r.inspectionType() == InspectionType.CHECK_IN && res.getStatus() != ReservationStatus.CONFIRMEE)
            throw new ConflictException("Check-in requires a CONFIRMEE reservation (current: " + res.getStatus() + ")");
        if (r.inspectionType() == InspectionType.CHECK_OUT && res.getStatus() != ReservationStatus.EN_COURS)
            throw new ConflictException("Check-out requires an EN_COURS reservation (current: " + res.getStatus() + ")");
        if (inspections.existsByReservationIdAndInspectionType(id, r.inspectionType()))
            throw new ConflictException("A " + r.inspectionType() + " inspection already exists for reservation " + id);

        if (r.inspectionType() == InspectionType.CHECK_OUT && r.odometerReading() != null) {
            inspections.findByReservationIdAndInspectionType(id, InspectionType.CHECK_IN).ifPresent(in -> {
                if (in.getOdometerReading() != null && r.odometerReading() < in.getOdometerReading())
                    throw new BadRequestException("odometerReading must not be lower than at check-in");
            });
        }

        VehicleInspection i = new VehicleInspection();
        i.setReservation(res);
        i.setInspectionType(r.inspectionType());
        i.setOdometerReading(r.odometerReading());
        i.setObservations(r.observations());
        i.setDamageReport(r.damageReport());
        i.setInspectionResult(r.inspectionResult());
        i.setInspectedAt(LocalDateTime.now());

        if (r.inspectionType() == InspectionType.CHECK_IN) {
            res.setStatus(ReservationStatus.EN_COURS);
            res.getVehicle().setStatus(VehicleStatus.LOUE);
            events.publishEvent(new DomainEvent("rental.started", id, res.getCustomerSubject()));
        } else {
            res.setStatus(ReservationStatus.TERMINEE);
            boolean hasDamage = r.inspectionResult() == InspectionResult.DOMMAGES_CONSTATES
                    || (r.damageReport() != null && !r.damageReport().isBlank());
            res.getVehicle().setStatus(hasDamage ? VehicleStatus.MAINTENANCE : VehicleStatus.DISPONIBLE);
            events.publishEvent(new RentalCompletedLocalEvent(
                    res.getId(), res.getVehicle().getId(), res.getCustomerSubject(),
                    r.inspectionResult().name(), hasDamage));
        }
        return InspectionResponse.from(inspections.save(i));
    }

    private RentalReservation find(Long id) {
        return reservations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation with id " + id + " not found"));
    }
}
