package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.lieux.entities.DossierModeration;

import java.util.Optional;

public interface DossierModerationRepository
        extends JpaRepository<DossierModeration, Long> {

    // F5 - Rechercher le dossier associé à une photo
    Optional<DossierModeration> findByPhoto_Id(Long photoId);

    // Protection de la modification et de la suppression
    boolean existsByPhoto_Id(Long photoId);
}