
package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.lieux.entities.SignalementPhoto;

import java.util.List;

public interface SignalementPhotoRepository
        extends JpaRepository<SignalementPhoto, Long> {

    boolean existsByEventId(String eventId);

    boolean existsByReclamationId(Long reclamationId);

    List<SignalementPhoto>
    findByDossier_IdOrderByDateSignalementAsc(
            Long dossierId
    );

    long countByDossier_Id(Long dossierId);

}
