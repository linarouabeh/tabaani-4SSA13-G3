package tn.esprit.tabaani.voyages.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.voyages.entity.Invitation;

import java.util.List;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {

    List<Invitation> findByVoyageId(Long voyageId);
}
