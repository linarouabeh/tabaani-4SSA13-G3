package tn.esprit.tabaani.covoiturageservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.covoiturageservice.entities.TrajetOutbox;

import java.util.List;

public interface TrajetOutboxRepository extends JpaRepository<TrajetOutbox, Long> {
    List<TrajetOutbox> findTop50ByOrderByIdAsc();
}
