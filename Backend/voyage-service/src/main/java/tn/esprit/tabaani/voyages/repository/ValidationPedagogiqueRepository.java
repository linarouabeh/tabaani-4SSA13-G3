package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.voyages.entity.ValidationPedagogique;

import java.util.Optional;

public interface ValidationPedagogiqueRepository extends JpaRepository<ValidationPedagogique, Long> {

    Optional<ValidationPedagogique> findByVoyageId(Long voyageId);
}
