package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.tabaani.lieux.entities.TrajetAnnule;

import java.util.Optional;

public interface TrajetAnnuleRepository
        extends JpaRepository<TrajetAnnule, Long> {

    // ==========================================
    // Vérifier si un événement existe
    // ==========================================

    boolean existsByEventId(String eventId);

    // ==========================================
    // F7 - Retrouver une annulation par EventId
    // pour distinguer doublon et collision
    // ==========================================

    Optional<TrajetAnnule> findByEventId(String eventId);
}