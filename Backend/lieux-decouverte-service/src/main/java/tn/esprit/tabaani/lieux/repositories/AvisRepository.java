
package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.lieux.entities.Avis;

import java.util.List;
import java.util.Optional;

public interface AvisRepository extends JpaRepository<Avis, Long> {

    List<Avis> findByLieu_IdOrderByIdAsc(Long lieuId);

    Optional<Avis> findByIdAndLieu_Id(Long id, Long lieuId);

    // Vérifier si le lieu possède des avis
    boolean existsByLieu_Id(Long lieuId);
}
