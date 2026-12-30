package tn.esprit.awd.vehiclerental.service;

import tn.esprit.awd.vehiclerental.security.AccessGuard;
import tn.esprit.awd.vehiclerental.messaging.DomainEvent;
import org.springframework.security.access.AccessDeniedException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.awd.vehiclerental.client.CustomerVerifier;
import tn.esprit.awd.vehiclerental.client.PaymentClient;
import tn.esprit.awd.vehiclerental.client.PaymentGateway;
import tn.esprit.awd.vehiclerental.client.UserClient;
import tn.esprit.awd.vehiclerental.dto.*;
import tn.esprit.awd.vehiclerental.entity.*;
import tn.esprit.awd.vehiclerental.exception.*;
import tn.esprit.awd.vehiclerental.messaging.RentalCompletedLocalEvent;
import tn.esprit.awd.vehiclerental.messaging.ReservationCancelledEvent;
import tn.esprit.awd.vehiclerental.messaging.ReservationRequestedEvent;
import tn.esprit.awd.vehiclerental.repository.*;
import java.math.BigDecimal;
import java.time.Duration;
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
    private final CustomerVerifier customers;
    private final PaymentGateway payments;
    private final ApplicationEventPublisher events;
    private final AccessGuard guard;

    public RentalService(VehicleRepository vehicles, RentalReservationRepository reservations,
                         VehicleAvailabilityRepository availabilities, VehicleInspectionRepository inspections,
                         CustomerVerifier customers, PaymentGateway payments, ApplicationEventPublisher events,
                         AccessGuard guard) {
        this.guard = guard;
        this.vehicles = vehicles;
        this.reservations = reservations;
        this.availabilities = availabilities;
        this.inspections = inspections;
        this.customers = customers;
        this.payments = payments;
        this.events = events;
    }

    /** Sync 1 MS (USER) + Async 1 (deposit.requested). */
    public ReservationResponse create(ReservationRequest r) {
        guard.check(r.customerId(), false);
        customers.assertCustomer(r.customerId());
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

        long hours = Duration.between(r.pickupDateTime(), r.returnDateTime()).toHours();
        long days = Math.max(1, (long) Math.ceil(hours / 24.0));

        RentalReservation res = new RentalReservation();
        res.setVehicle(v);
        res.setCustomerId(r.customerId());
        res.setPickupDateTime(r.pickupDateTime());
        res.setReturnDateTime(r.returnDateTime());
        res.setTotalAmount(v.getPricePerDay().multiply(BigDecimal.valueOf(days)));
        res.setDepositAmount(v.getDepositAmount());
        res.setStatus(ReservationStatus.EN_ATTENTE_CAUTION);
        RentalReservation saved = reservations.save(res);
        events.publishEvent(new ReservationRequestedEvent(saved.getId(), saved.getCustomerId(), saved.getDepositAmount()));
        return ReservationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public ReservationResponse get(Long id) {
        RentalReservation res = find(id);
        guard.check(res.getCustomerId(), true);
        return ReservationResponse.from(res);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> list(Long customerId) {
        Long own = guard.ownerRestriction(true);
        if (own != null) {
            if (customerId != null && !own.equals(customerId)) throw new AccessDeniedException("Not your reservations");
            customerId = own;
        }
        List<RentalReservation> l = customerId != null ? reservations.findByCustomerId(customerId) : reservations.findAll();
        return l.stream().map(ReservationResponse::from).toList();
    }

    /**
     * Sync avec 2 MS : USER (profil client) + PAYMENT (statut caution).
     * Métier : dossier agent avant remise des clés.
     */
    @Transactional(readOnly = true)
    public DossierResponse dossier(Long id) {
        RentalReservation res = find(id);
        guard.check(res.getCustomerId(), true);
        ReservationResponse reservation = ReservationResponse.from(res);

        UserClient.UserDto user = customers.findUser(res.getCustomerId());
        DossierResponse.CustomerSnapshot customer = user == null ? null
                : new DossierResponse.CustomerSnapshot(user.id(), user.fullName(), user.email(),
                user.phone(), user.city(), user.role(), user.active());

        PaymentClient.PaymentDto pay = payments.findByReservation(id);
        DossierResponse.DepositSnapshot deposit = pay == null ? null
                : new DossierResponse.DepositSnapshot(pay.id(), pay.amount(), pay.status(),
                pay.failureReason(), pay.processedAt());

        String eligibility = computeEligibility(res, user, pay);
        return new DossierResponse(reservation, customer, deposit, eligibility);
    }

    /**
     * Sync avec 2 MS : USER (client actif) + PAYMENT (caution SUCCEEDED),
     * puis CHECK_IN → EN_COURS.
     */
    public InspectionResponse handover(Long id, HandoverRequest r) {
        RentalReservation res = find(id);
        if (res.getStatus() != ReservationStatus.CONFIRMEE)
            throw new ConflictException("Handover requires CONFIRMEE reservation (current: " + res.getStatus() + ")");

        customers.assertCustomer(res.getCustomerId());
        payments.assertDepositSucceeded(id);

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
        events.publishEvent(new DomainEvent("rental.started", id, res.getCustomerId()));
        return InspectionResponse.from(inspections.save(i));
    }

    public ReservationResponse confirm(Long id) {
        RentalReservation res = find(id);
        if (res.getStatus() != ReservationStatus.EN_ATTENTE_CAUTION)
            throw new ConflictException("Reservation " + id + " cannot be confirmed from status " + res.getStatus());
        res.setStatus(ReservationStatus.CONFIRMEE);
        events.publishEvent(new DomainEvent("reservation.confirmed", id, res.getCustomerId()));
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
            return java.util.Optional.of(new ReservationCancelledEvent(id, res.getCustomerId(), res.getDepositAmount()));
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
        guard.check(res.getCustomerId(), false);
        if (res.getStatus() == ReservationStatus.TERMINEE || res.getStatus() == ReservationStatus.ANNULEE
                || res.getStatus() == ReservationStatus.EN_COURS)
            throw new ConflictException("Reservation " + id + " cannot be cancelled from status " + res.getStatus());

        boolean wasConfirmed = res.getStatus() == ReservationStatus.CONFIRMEE;
        res.setStatus(ReservationStatus.ANNULEE);
        events.publishEvent(new DomainEvent("reservation.cancelled", id, res.getCustomerId()));
        if (wasConfirmed) {
            events.publishEvent(new ReservationCancelledEvent(res.getId(), res.getCustomerId(), res.getDepositAmount()));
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

        if (r.inspectionType() == InspectionType.CHECK_IN) {
            customers.assertCustomer(res.getCustomerId());
            payments.assertDepositSucceeded(id);
        } else if (r.odometerReading() != null) {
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
            events.publishEvent(new DomainEvent("rental.started", id, res.getCustomerId()));
        } else {
            res.setStatus(ReservationStatus.TERMINEE);
            boolean hasDamage = r.inspectionResult() == InspectionResult.DOMMAGES_CONSTATES
                    || (r.damageReport() != null && !r.damageReport().isBlank());
            res.getVehicle().setStatus(hasDamage ? VehicleStatus.MAINTENANCE : VehicleStatus.DISPONIBLE);
            events.publishEvent(new RentalCompletedLocalEvent(
                    res.getId(), res.getVehicle().getId(), res.getCustomerId(),
                    r.inspectionResult().name(), hasDamage));
        }
        return InspectionResponse.from(inspections.save(i));
    }

    private String computeEligibility(RentalReservation res, UserClient.UserDto user, PaymentClient.PaymentDto pay) {
        if (res.getStatus() != ReservationStatus.CONFIRMEE) return "NOT_READY_STATUS";
        if (user != null && !user.active()) return "CUSTOMER_DISABLED";
        if (user != null && !"CLIENT".equalsIgnoreCase(user.role())) return "CUSTOMER_NOT_CLIENT";
        if (pay == null) return "DEPOSIT_MISSING";
        if (!"SUCCEEDED".equalsIgnoreCase(pay.status())) return "DEPOSIT_NOT_SUCCEEDED";
        return "READY_FOR_HANDOVER";
    }

    private RentalReservation find(Long id) {
        return reservations.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation with id " + id + " not found"));
    }
}
