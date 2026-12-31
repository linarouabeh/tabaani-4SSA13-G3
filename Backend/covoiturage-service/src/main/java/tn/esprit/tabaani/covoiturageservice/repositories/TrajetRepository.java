package tn.esprit.tabaani.covoiturageservice.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;

import java.util.List;
import java.util.Optional;

public interface TrajetRepository
        extends JpaRepository<Trajet, Long> {

    /**
     * Candidats a la recherche de trajets disponibles : uniquement les trajets
     * PROGRAMME avec au moins une place libre. Les filtres de villes, de
     * creneau horaire et le tri sont appliques cote service (recherche
     * insensible a la casse et aux espaces parasites).
     */
    List<Trajet> findByStatutAndPlacesDisponiblesGreaterThan(StatutTrajet statut, Integer places);

    /**
     * Recherche d'un trajet avec verrou pessimiste (SELECT ... FOR UPDATE).
     * Sert à sérialiser les mises à jour du nombre de places disponibles
     * lors de la création / modification / suppression d'une réservation,
     * afin d'éviter les sur-réservations en cas de demandes simultanées.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Trajet t WHERE t.id = :id")
    Optional<Trajet> findByIdForUpdate(@Param("id") Long id);

    /** Utilisé avant la suppression d'un conducteur (vérifier ses trajets).
     *  Syntaxe "Conducteur_Id" (underscore) pour traverser l'association conducteur.id. */
    boolean existsByConducteur_Id(Long conducteurId);
}
