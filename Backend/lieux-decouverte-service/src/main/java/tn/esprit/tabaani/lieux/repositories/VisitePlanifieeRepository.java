package tn.esprit.tabaani.lieux.repositories;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.tabaani.lieux.entities.VisitePlanifiee;

import java.util.List;

public interface VisitePlanifieeRepository
        extends JpaRepository<VisitePlanifiee, Long> {

    // ==========================================
    // F7 - Retrouver les visites liées
    // à un trajet annulé
    // ==========================================

    @Query("""
            SELECT DISTINCT v
            FROM VisitePlanifiee v
            JOIN v.trajetIds t
            WHERE t = :trajetId
            """)
    List<VisitePlanifiee> findByTrajetId(
            @Param("trajetId") Long trajetId
    );

    // ==========================================
    // F7 - Retrouver et verrouiller les visites
    // avant leur modification
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT v
            FROM VisitePlanifiee v
            WHERE :trajetId MEMBER OF v.trajetIds
            ORDER BY v.id ASC
            """)
    List<VisitePlanifiee> findByTrajetIdForUpdate(
            @Param("trajetId") Long trajetId
    );

    // ==========================================
    // Retrouver les visites d'un voyage
    // ==========================================

    @EntityGraph(attributePaths = {"lieu", "trajetIds"})
    List<VisitePlanifiee> findByVoyageId(Long voyageId);

    // ==========================================
    // Retrouver les visites d'un lieu
    // ==========================================

    @EntityGraph(attributePaths = {"lieu", "trajetIds"})
    List<VisitePlanifiee> findByLieu_Id(Long lieuId);

    // ==========================================
    // Vérifier si le lieu possède
    // des visites planifiées
    // ==========================================

    boolean existsByLieu_Id(Long lieuId);
}