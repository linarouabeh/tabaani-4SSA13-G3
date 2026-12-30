
package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OffreCovoiturageRepository
        extends JpaRepository<OffreCovoiturage, Long> {

    @Query("""
            SELECT o FROM OffreCovoiturage o
            WHERE LOWER(TRIM(o.depart)) = LOWER(TRIM(:depart))
              AND LOWER(TRIM(o.destination)) = LOWER(TRIM(:destination))
              AND o.offreDisponible = true
              AND o.supprime = false
              AND o.statut = :statut
              AND o.placesDisponibles >= :nombrePersonnes
              AND o.dateDepart > :maintenant
              AND o.dateDepart >= :departMin
              AND o.dateArriveeEstimee IS NOT NULL
              AND o.dateArriveeEstimee <= :arriveeMax
            ORDER BY o.prixParPlace ASC,
                     o.dateArriveeEstimee ASC,
                     o.trajetId ASC
            """)
    List<OffreCovoiturage> rechercherOffresDisponibles(
            @Param("depart") String depart,
            @Param("destination") String destination,
            @Param("nombrePersonnes") Integer nombrePersonnes,
            @Param("maintenant") LocalDateTime maintenant,
            @Param("departMin") LocalDateTime departMin,
            @Param("arriveeMax") LocalDateTime arriveeMax,
            @Param("statut")
            tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut statut
    );

    long countByOffreDisponibleTrueAndSupprimeFalse();

    long countBySupprimeTrue();
}
