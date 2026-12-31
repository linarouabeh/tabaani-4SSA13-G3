package tn.esprit.marketplace.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.marketplace.entity.GearItem;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GearItemRepository extends JpaRepository<GearItem, Long> {
    List<GearItem> findByNameContainingIgnoreCase(String keyword);

    List<GearItem> findByStatus(String status);

    @Query("select g from GearItem g left join g.category c where g.status = 'AVAILABLE' " +
           "and (lower(g.name) like lower(concat('%', :kw, '%')) or lower(c.name) like lower(concat('%', :kw, '%'))) " +
           "and not exists (select r.id from GearReservation r where r.gear = g " +
           "and r.status in ('PENDING','CONFIRMED') and r.startDate <= :end and r.endDate >= :start) " +
           "and not exists (select a.id from GearAvailability a where a.gear = g " +
           "and a.available = false and a.startDate <= :end and a.endDate >= :start)")
    List<GearItem> findAvailable(@Param("kw") String keyword,
                                 @Param("start") LocalDate start, @Param("end") LocalDate end);

    // Verrou : empêche deux réservations simultanées du même matériel
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from GearItem g where g.id = :id")
    Optional<GearItem> findByIdForUpdate(@Param("id") Long id);

    // Matériel disponible (aucune réservation active) sur la période, hors matériel de l'utilisateur
    @Query("select g from GearItem g where g.status = 'AVAILABLE' and g.ownerId <> :userId " +
           "and lower(g.category.name) like lower(concat('%', :kw, '%')) " +
           "and not exists (select r.id from GearReservation r where r.gear = g " +
           "and r.status in ('PENDING','CONFIRMED') and r.startDate <= :end and r.endDate >= :start) " +
           "and not exists (select a.id from GearAvailability a where a.gear = g " +
           "and a.available = false and a.startDate <= :end and a.endDate >= :start)")
    List<GearItem> recommend(@Param("userId") Long userId, @Param("kw") String keyword,
                             @Param("start") LocalDate start, @Param("end") LocalDate end);
}
