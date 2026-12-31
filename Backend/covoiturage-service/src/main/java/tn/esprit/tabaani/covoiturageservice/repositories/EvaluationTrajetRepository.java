package tn.esprit.tabaani.covoiturageservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.tabaani.covoiturageservice.entities.EvaluationTrajet;

public interface EvaluationTrajetRepository
        extends JpaRepository<EvaluationTrajet, Long> {

    /** Utilisée avant la suppression d'un trajet (vérifier ses évaluations).
     *  Syntaxe "Trajet_Id" (underscore) pour traverser l'association trajet.id. */
    boolean existsByTrajet_Id(Long trajetId);
}
