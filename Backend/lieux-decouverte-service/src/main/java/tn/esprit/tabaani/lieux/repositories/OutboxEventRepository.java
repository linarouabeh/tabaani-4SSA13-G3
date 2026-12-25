package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import tn.esprit.tabaani.lieux.entities.OutboxEvent;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, String> {

    // Récupérer les événements prêts à être publiés.
    // SKIP LOCKED évite que deux instances
    // sélectionnent simultanément les mêmes lignes.

    @Query(value = """
            SELECT *
            FROM outbox_event
            WHERE published_at IS NULL
              AND next_attempt_at <= :maintenant
            ORDER BY next_attempt_at ASC, event_id ASC
            LIMIT 20
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> trouverEvenementsEnAttente(
            @Param("maintenant")
            LocalDateTime maintenant
    );

    // Nombre d'événements en attente de publication
    long countByPublishedAtIsNull();

    // Nombre d'événements publiés
    long countByPublishedAtIsNotNull();
}