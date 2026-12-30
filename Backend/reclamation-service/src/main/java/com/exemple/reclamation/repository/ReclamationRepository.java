package com.exemple.reclamation.repository;

import com.exemple.reclamation.entity.Reclamation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReclamationRepository extends JpaRepository<Reclamation, Long> {

    List<Reclamation> findByUtilisateurId(Long utilisateurId);

    List<Reclamation> findByReferenceTypeIgnoreCaseAndReferenceId(
            String referenceType, Long referenceId);
}
