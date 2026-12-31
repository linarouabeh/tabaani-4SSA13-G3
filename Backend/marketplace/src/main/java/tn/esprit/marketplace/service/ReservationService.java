package tn.esprit.marketplace.service;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.client.PaymentClient;
import tn.esprit.marketplace.client.PaymentDto;
import tn.esprit.marketplace.client.TripDto;
import tn.esprit.marketplace.entity.GearReservation;
import tn.esprit.marketplace.event.GearClaimRequestedEvent;
import tn.esprit.marketplace.repository.GearReservationRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReservationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

    private final GearReservationRepository reservationRepo;
    private final ReservationCore core;
    private final PartnerServices partners;
    private final PaymentClient paymentClient;

    public ReservationService(GearReservationRepository reservationRepo, ReservationCore core,
                              PartnerServices partners, PaymentClient paymentClient) {
        this.reservationRepo = reservationRepo;
        this.core = core;
        this.partners = partners;
        this.paymentClient = paymentClient;
    }

    public record ReservationRequest(Long gearId, Long renterId, Long tripId, LocalDate startDate, LocalDate endDate) {}

    /** condition : GOOD, DAMAGED ou LOST. openClaim=true : le propriétaire conteste, Réclamation décide. */
    public record ReturnRequest(String condition, BigDecimal damageCost, String description, Boolean openClaim) {}

    // SYNC (Utilisateurs + Voyages + Paiements) + publie gear.reservation.created
    public GearReservation create(ReservationRequest req) {
        partners.activeUser(req.renterId());                                       // Utilisateurs

        if (req.tripId() != null) {                                                // Voyages et sorties
            TripDto trip = partners.trip(req.tripId());
            if ("CANCELLED".equalsIgnoreCase(trip.status()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Le voyage est annulé");
            if (trip.participantIds() != null && !trip.participantIds().contains(req.renterId()))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Le locataire ne participe pas à ce voyage");
            if (req.startDate() != null && req.endDate() != null && trip.startDate() != null && trip.endDate() != null
                    && (req.startDate().isBefore(trip.startDate()) || req.endDate().isAfter(trip.endDate())))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La location doit être comprise dans les dates du voyage");
        }

        GearReservation r = core.reserve(req.gearId(), req.renterId(), req.tripId(),
                req.startDate(), req.endDate(), null);                             // disponibilité + montants

        try {                                                                      // Paiements et forfaits
            PaymentDto p = paymentClient.hold(new PaymentClient.HoldRequest(
                    req.renterId(), "GEAR_RESERVATION", r.getId(),
                    r.getTotalAmount().add(r.getDepositAmount()), "Location : " + r.getGear().getName()));
            core.attachPayment(r.getId(), p.id());
            if ("COMPLETED".equalsIgnoreCase(p.status())) {
                core.confirmPayment(r.getId(), p.id());
            }
        } catch (FeignException e) {
            core.cancel(r.getId(), "PAYMENT_FAILED");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Paiement impossible : réservation annulée");
        }

        GearReservation saved = reservationRepo.findById(r.getId()).orElse(r);
        core.publish("gear.reservation.created", core.eventOf(saved, null));
        return saved;
    }

    public GearReservation update(Long id, ReservationRequest req) {
        GearReservation r = reservationRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (r.getTripId() != null && req.startDate() != null && req.endDate() != null) {
            TripDto trip = partners.trip(r.getTripId());
            if (trip.startDate() != null && trip.endDate() != null
                    && (req.startDate().isBefore(trip.startDate()) || req.endDate().isAfter(trip.endDate())))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Dates hors du voyage");
        }
        return core.changeDates(id, req.startDate(), req.endDate());
    }

    // SYNC (Paiements) : retour du matériel + règlement de la caution
    // retard = 1.5 x prix/jour par jour de retard ; dégât = damageCost ; perte = toute la caution
    // Si openClaim=true (DAMAGED/LOST) : la caution reste bloquée et Réclamation tranche (async)
    public Map<String, Object> returnGear(Long id, ReturnRequest req) {
        GearReservation r = reservationRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation introuvable"));
        if (!"CONFIRMED".equals(r.getStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Seule une réservation confirmée peut être retournée");
        if (r.getPaymentId() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Aucun paiement associé à cette réservation");

        String condition = (req == null || req.condition() == null) ? "GOOD" : req.condition().toUpperCase();
        if (!List.of("GOOD", "DAMAGED", "LOST").contains(condition))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "condition : GOOD, DAMAGED ou LOST");

        BigDecimal deposit = r.getDepositAmount() == null ? BigDecimal.ZERO : r.getDepositAmount();
        long lateDays = Math.max(0, ChronoUnit.DAYS.between(r.getEndDate(), LocalDate.now()));
        BigDecimal lateFee = r.getGear().getPricePerDay()
                .multiply(BigDecimal.valueOf(lateDays))
                .multiply(new BigDecimal("1.5"))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal damage = switch (condition) {
            case "LOST" -> deposit;
            case "DAMAGED" -> (req != null && req.damageCost() != null) ? req.damageCost() : BigDecimal.ZERO;
            default -> BigDecimal.ZERO;
        };

        Map<String, Object> res = new LinkedHashMap<>();

        // Litige : on garde la caution et on demande à Réclamation de trancher (ASYNC)
        if (req != null && Boolean.TRUE.equals(req.openClaim()) && !condition.equals("GOOD")) {
            GearReservation saved = core.markReturned(id, "DISPUTED");
            core.publish("gear.claim.requested", new GearClaimRequestedEvent(
                    saved.getId(), saved.getGear().getId(), saved.getGear().getName(),
                    saved.getGear().getOwnerId(), saved.getRenterId(), saved.getTripId(),
                    condition, req.description(), deposit, lateFee.add(damage), lateDays));
            res.put("reservation", saved);
            res.put("claimRequested", true);
            res.put("depositStatus", "DISPUTED");
            return res;
        }

        BigDecimal due = lateFee.add(damage);
        BigDecimal deduction = due.min(deposit);
        BigDecimal refund = deposit.subtract(deduction);
        BigDecimal extraDue = due.subtract(deduction);

        try {                                                                      // Paiements et forfaits
            paymentClient.settleDeposit(r.getPaymentId(), new PaymentClient.DepositSettlement(
                    refund, deduction, "Retour " + condition + ", retard " + lateDays + " j"));
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Règlement de la caution impossible");
        }

        String depositStatus = deduction.signum() == 0 ? "RELEASED"
                : refund.signum() == 0 ? "CAPTURED" : "PARTIALLY_CAPTURED";
        GearReservation saved = core.markReturned(id, depositStatus);

        res.put("reservation", saved);
        res.put("claimRequested", false);
        res.put("lateDays", lateDays);
        res.put("lateFee", lateFee);
        res.put("damageCost", damage);
        res.put("depositRefunded", refund);
        res.put("depositCaptured", deduction);
        res.put("extraAmountDue", extraDue);
        return res;
    }

    // ASYNC (Réclamation -> Paiements) : applique la décision d'une réclamation sur la caution
    public void settleAfterClaim(Long reservationId, BigDecimal ownerAmount) {
        GearReservation r = reservationRepo.findById(reservationId).orElse(null);
        if (r == null || !"DISPUTED".equals(r.getDepositStatus()) || r.getPaymentId() == null) return; // idempotent

        BigDecimal deposit = r.getDepositAmount() == null ? BigDecimal.ZERO : r.getDepositAmount();
        BigDecimal capture = (ownerAmount == null ? BigDecimal.ZERO : ownerAmount.max(BigDecimal.ZERO)).min(deposit);
        BigDecimal refund = deposit.subtract(capture);
        try {
            paymentClient.settleDeposit(r.getPaymentId(), new PaymentClient.DepositSettlement(
                    refund, capture, "Décision de la réclamation"));
        } catch (FeignException e) {
            log.error("Règlement de la caution impossible pour la réservation {} : {}", reservationId, e.getMessage());
            return;
        }
        String ds = capture.signum() == 0 ? "RELEASED" : refund.signum() == 0 ? "CAPTURED" : "PARTIALLY_CAPTURED";
        core.updateDepositStatus(reservationId, ds);
    }
}
