
package tn.esprit.tabaani.lieux.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.tabaani.lieux.entities.EvenementTrajetTraite;

import java.util.List;
import java.util.UUID;

@Repository
public interface EvenementTrajetTraiteRepository
        extends JpaRepository<EvenementTrajetTraite, UUID> {

    List<EvenementTrajetTraite>
    findByTrajetIdOrderByVersionEvenementDesc(Long trajetId);

    long countByTrajetId(Long trajetId);

    long countByAppliqueTrue();

    long countByAppliqueFalse();
}
