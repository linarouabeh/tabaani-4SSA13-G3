package tn.esprit.marketplace.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.marketplace.entity.GearReview;

public interface GearReviewRepository extends JpaRepository<GearReview, Long> {

    @Query("select avg(r.rating) from GearReview r where r.gear.id = :gearId")
    Double averageRating(@Param("gearId") Long gearId);

    boolean existsByGear_IdAndReviewerId(Long gearId, Long reviewerId);

    long countByGearId(Long gearId);
}
