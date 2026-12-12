package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.voyages.entity.Participation;

import java.util.List;

public interface ParticipationRepository extends JpaRepository<Participation, Long> {

    List<Participation> findByVoyageId(Long voyageId);

    boolean existsByVoyageIdAndUtilisateurId(Long voyageId, Long utilisateurId);

    long countByVoyageIdAndStatutNot(Long voyageId, String statut);
}
