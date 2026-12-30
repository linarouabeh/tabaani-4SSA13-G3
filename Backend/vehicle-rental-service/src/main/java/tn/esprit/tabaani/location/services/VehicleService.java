package tn.esprit.tabaani.location.services;

import tn.esprit.tabaani.location.config.AccessGuard;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.location.dto.*;
import tn.esprit.tabaani.location.entities.*;
import tn.esprit.tabaani.location.exceptions.*;
import tn.esprit.tabaani.location.repositories.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class VehicleService {

    static final Set<ReservationStatus> ACTIVE =
            EnumSet.of(ReservationStatus.EN_ATTENTE_CAUTION, ReservationStatus.CONFIRMEE, ReservationStatus.EN_COURS);

    private final VehicleRepository vehicles;
    private final VehicleAvailabilityRepository availabilities;
    private final RentalReservationRepository reservations;
    private final AccessGuard guard;

    public VehicleService(VehicleRepository vehicles, VehicleAvailabilityRepository availabilities,
                          RentalReservationRepository reservations, AccessGuard guard) {
        this.guard = guard;
        this.vehicles = vehicles;
        this.availabilities = availabilities;
        this.reservations = reservations;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> search(String city, VehicleStatus status, LocalDateTime from, LocalDateTime to) {
        if ((from == null) != (to == null)) throw new BadRequestException("Both 'from' and 'to' are required together");
        List<Vehicle> result;
        if (from != null) {
            if (!to.isAfter(from)) throw new BadRequestException("'to' must be after 'from'");
            result = new java.util.ArrayList<>(vehicles.findFreeBetween(status != null ? status : VehicleStatus.DISPONIBLE, ACTIVE, from, to));
            if (status == null) result.addAll(vehicles.findFreeBetween(VehicleStatus.LOUE, ACTIVE, from, to));
            result = result.stream().filter(v -> !isBlocked(v.getId(), from, to)).toList();
            if (city != null) result = result.stream().filter(v -> v.getCity().equalsIgnoreCase(city)).toList();
        } else if (city != null && status != null) result = vehicles.findByCityIgnoreCaseAndStatus(city, status);
        else if (city != null) result = vehicles.findByCityIgnoreCase(city);
        else if (status != null) result = vehicles.findByStatus(status);
        else result = vehicles.findAll();
        return result.stream().map(VehicleResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(Long id) { return VehicleResponse.from(find(id)); }

    public VehicleResponse create(VehicleRequest r) {
        if (vehicles.existsByRegistrationNumberIgnoreCase(r.registrationNumber()))
            throw new ConflictException("A vehicle with registration " + r.registrationNumber() + " already exists");
        Vehicle v = new Vehicle();
        v.setOwnerSubject(guard.currentSubject());
        apply(v, r);
        return VehicleResponse.from(vehicles.save(v));
    }

    public VehicleResponse update(Long id, VehicleRequest r) {
        Vehicle v = find(id);
        guard.check(v.getOwnerSubject(), false);
        if (!v.getRegistrationNumber().equalsIgnoreCase(r.registrationNumber())
                && vehicles.existsByRegistrationNumberIgnoreCase(r.registrationNumber()))
            throw new ConflictException("A vehicle with registration " + r.registrationNumber() + " already exists");
        apply(v, r);
        return VehicleResponse.from(vehicles.save(v));
    }

    public VehicleResponse updateStatus(Long id, VehicleStatus status) {
        Vehicle v = find(id);
        guard.check(v.getOwnerSubject(), false);
        v.setStatus(status);
        return VehicleResponse.from(v);
    }

    public void delete(Long id) {
        Vehicle v = find(id);
        guard.check(v.getOwnerSubject(), false);
        if (reservations.existsByVehicleIdAndStatusIn(id, ACTIVE))
            throw new ConflictException("Vehicle " + id + " has active reservations; cancel them first");
        vehicles.delete(v);
    }

    public AvailabilityResponse addAvailability(Long vehicleId, AvailabilityRequest r) {
        Vehicle v = find(vehicleId);
        guard.check(v.getOwnerSubject(), false);
        if (r.endDate().isBefore(r.startDate())) throw new BadRequestException("endDate must not be before startDate");
        VehicleAvailability a = new VehicleAvailability();
        a.setVehicle(v);
        a.setStartDate(r.startDate());
        a.setEndDate(r.endDate());
        a.setIsAvailable(r.isAvailable());
        a.setNotes(r.notes());
        return AvailabilityResponse.from(availabilities.save(a));
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> listAvailabilities(Long vehicleId) {
        find(vehicleId);
        return availabilities.findByVehicleId(vehicleId).stream().map(AvailabilityResponse::from).toList();
    }

    /** Devis attendu par le service Lieux (optimisation du transport). */
    @Transactional(readOnly = true)
    public DevisResponse devis(Long id, LocalDateTime from, LocalDateTime to) {
        if (!to.isAfter(from)) throw new BadRequestException("'to' must be after 'from'");
        Vehicle v = find(id);
        boolean available = (v.getStatus() == VehicleStatus.DISPONIBLE || v.getStatus() == VehicleStatus.LOUE)
                && !isBlocked(id, from, to)
                && !reservations.existsOverlap(id, ACTIVE, from, to);
        BigDecimal deposit = v.getDepositAmount() != null ? v.getDepositAmount() : BigDecimal.ZERO;
        return new DevisResponse(id, available, price(v, from, to), deposit);
    }

    static BigDecimal price(Vehicle v, LocalDateTime from, LocalDateTime to) {
        long days = Math.max(1, (long) Math.ceil(Duration.between(from, to).toHours() / 24.0));
        return v.getPricePerDay().multiply(BigDecimal.valueOf(days));
    }

    private boolean isBlocked(Long vehicleId, LocalDateTime from, LocalDateTime to) {
        return availabilities.existsBlockedOverlap(vehicleId, from.toLocalDate(), to.toLocalDate());
    }

    private Vehicle find(Long id) {
        return vehicles.findById(id).orElseThrow(() -> new ResourceNotFoundException("Vehicle with id " + id + " not found"));
    }

    private void apply(Vehicle v, VehicleRequest r) {
        v.setMake(r.make());
        v.setModel(r.model());
        v.setRegistrationNumber(r.registrationNumber());
        v.setBodyType(r.bodyType());
        v.setSeatingCapacity(r.seatingCapacity());
        v.setTransmissionType(r.transmissionType());
        v.setFuelType(r.fuelType());
        v.setCity(r.city());
        v.setPricePerDay(r.pricePerDay());
        v.setDepositAmount(r.depositAmount() != null ? r.depositAmount() : BigDecimal.ZERO);
        v.setOwnerId(r.ownerId());
    }
}
