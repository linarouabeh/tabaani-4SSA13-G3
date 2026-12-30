package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.voyages.entity.Etape;

import java.util.List;

public interface EtapeRepository extends JpaRepository<Etape, Long> {

    List<Etape> findByVoyageIdOrderByOrdreAsc(Long voyageId);
}
