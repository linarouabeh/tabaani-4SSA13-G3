package tn.esprit.marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.marketplace.entity.GearReservation;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GearReservationRepository extends JpaRepository<GearReservation, Long> {

    @Query("select count(r) > 0 from GearReservation r where r.gear.id = :gearId " +
           "and r.status in ('PENDING','CONFIRMED') and r.startDate <= :end and r.endDate >= :start")
    boolean existsOverlap(@Param("gearId") Long gearId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    boolean existsByGear_IdAndRenterIdAndStatus(Long gearId, Long renterId, String status);

    @Query("select count(r) > 0 from GearReservation r where r.gear.id = :gearId and r.id <> :id " +
           "and r.status in ('PENDING','CONFIRMED') and r.startDate <= :end and r.endDate >= :start")
    boolean existsOtherOverlap(@Param("gearId") Long gearId, @Param("id") Long id,
                               @Param("start") LocalDate start, @Param("end") LocalDate end);

    Optional<GearReservation> findBySagaId(String sagaId);

    List<GearReservation> findByRenterIdOrderByCreatedAtDesc(Long renterId);

    List<GearReservation> findByTripIdAndStatusIn(Long tripId, List<String> statuses);
}
