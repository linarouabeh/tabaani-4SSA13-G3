
package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import tn.esprit.tabaani.lieux.entities.FermetureLieu;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface FermetureLieuRepository
        extends JpaRepository<FermetureLieu, Long> {

    // ==========================================
    // Liste des fermetures d'un lieu
    // ==========================================

    List<FermetureLieu> findByLieuIdOrderByDateDebutAsc(
            Long lieuId
    );

    // ==========================================
    // Vérifier si le lieu possède des fermetures
    // ==========================================

    boolean existsByLieu_Id(Long lieuId);

    // ==========================================
    // Vérifier si une visite chevauche
    // une période de fermeture
    // ==========================================

    @Query("""
            SELECT COUNT(f)
            FROM FermetureLieu f
            WHERE f.lieu.id = :lieuId
            AND f.dateDebut < :fin
            AND f.dateFin > :debut
            """)
    long compterFermetures(
            @Param("lieuId") Long lieuId,
            @Param("debut") LocalDateTime debut,
            @Param("fin") LocalDateTime fin
    );

    // ==========================================
    // Récupérer les identifiants des lieux fermés
    // pendant une période
    // ==========================================

    @Query("""
            SELECT DISTINCT f.lieu.id
            FROM FermetureLieu f
            WHERE f.dateDebut < :fin
            AND f.dateFin > :debut
            """)
    List<Long> trouverIdsLieuxFermes(
            @Param("debut") LocalDateTime debut,
            @Param("fin") LocalDateTime fin
    );
}
