package tn.esprit.tabaani.covoiturageservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.StatutReservation;

import java.util.Collection;

public interface ReservationTrajetRepository
        extends JpaRepository<ReservationTrajet, Long> {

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
