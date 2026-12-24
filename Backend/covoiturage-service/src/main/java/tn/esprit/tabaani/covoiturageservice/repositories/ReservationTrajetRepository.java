package tn.esprit.tabaani.covoiturageservice.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.StatutReservation;

import java.util.Collection;
import java.util.Optional;

public interface ReservationTrajetRepository
        extends JpaRepository<ReservationTrajet, Long> {

    interface Etat {
        StatutReservation getStatut();
        Long getPaiementId();
    }

    Optional<Etat> findEtatById(Long id);

    boolean existsByPaiementId(Long paiementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReservationTrajet r where r.id = :id")
    Optional<ReservationTrajet> verrouiller(@Param("id") Long id);

    /**
     * Un étudiant ne peut pas avoir deux réservations actives sur le même trajet.
     * Attention : la syntaxe "Trajet_Id" (avec underscore) traverse l'association
     * JPA trajet.id ; la forme "TrajetId" pointerait vers le getter @Transient
     * non persisté de l'entité et ferait échouer la création de la requête.
     */
    boolean existsByTrajet_IdAndPassagerIdAndStatutIn(Long trajetId, Long passagerId, Collection<StatutReservation> statuts);

    /** Vérifie qu'un passager a réellement effectué le trajet (réservation CONFIRMEE). */
    boolean existsByTrajet_IdAndPassagerIdAndStatut(Long trajetId, Long passagerId, StatutReservation statut);

    /** Utilisée avant la suppression d'un trajet (vérifier ses réservations). */
    boolean existsByTrajet_Id(Long trajetId);
}
