package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.voyages.entity.Voyage;

public interface VoyageRepository extends JpaRepository<Voyage, Long> {
}
