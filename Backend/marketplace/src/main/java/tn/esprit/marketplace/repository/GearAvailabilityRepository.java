package tn.esprit.marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.marketplace.entity.GearAvailability;
import java.time.LocalDate;

public interface GearAvailabilityRepository extends JpaRepository<GearAvailability, Long> {
    @org.springframework.data.jpa.repository.Query("select count(a) > 0 from GearAvailability a where a.gear.id = :gearId " +
           "and a.available = false and a.startDate <= :end and a.endDate >= :start")
    boolean isBlocked(@org.springframework.data.repository.query.Param("gearId") Long gearId,
                      @org.springframework.data.repository.query.Param("start") LocalDate start,
                      @org.springframework.data.repository.query.Param("end") LocalDate end);

    void deleteByGear_IdAndStartDateAndEndDate(Long gearId, LocalDate startDate, LocalDate endDate);
}
