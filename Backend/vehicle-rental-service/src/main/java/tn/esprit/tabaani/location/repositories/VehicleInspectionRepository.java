package tn.esprit.tabaani.location.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.location.entities.InspectionType;
import tn.esprit.tabaani.location.entities.VehicleInspection;

public interface VehicleInspectionRepository extends JpaRepository<VehicleInspection, Long> {
    boolean existsByReservationIdAndInspectionType(Long reservationId, InspectionType type);

    java.util.Optional<VehicleInspection> findByReservationIdAndInspectionType(Long reservationId,
            InspectionType inspectionType);
}
