package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.tabaani.voyages.entity.Participation;

import java.util.Collection;
import java.util.List;

@Repository
public interface ParticipationRepository extends JpaRepository<Participation, Long> {

    List<Participation> findByVoyageId(Long voyageId);

    boolean existsByVoyageIdAndUtilisateurId(Long voyageId, Long utilisateurId);

    long countByVoyageIdAndStatutNot(Long voyageId, String statut);

    // F5 / F6 / F7
    long countByVoyageIdAndStatutIn(Long voyageId, Collection<String> statuts);

    long countByVoyageIdAndStatut(Long voyageId, String statut);

    List<Participation> findByVoyageIdAndStatut(Long voyageId, String statut);

    List<Participation> findByVoyageIdAndStatutOrderByDateInscriptionAsc(Long voyageId, String statut);
}
