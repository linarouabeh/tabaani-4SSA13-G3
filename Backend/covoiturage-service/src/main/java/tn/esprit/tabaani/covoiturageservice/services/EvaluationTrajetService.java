package tn.esprit.tabaani.covoiturageservice.services;

import tn.esprit.tabaani.covoiturageservice.entities.EvaluationTrajet;
import java.util.List;

public interface EvaluationTrajetService {

    EvaluationTrajet ajouter(EvaluationTrajet evaluation);

    List<EvaluationTrajet> lister();

    EvaluationTrajet trouverParId(Long id);

    EvaluationTrajet modifier(Long id, EvaluationTrajet evaluation);

    void supprimer(Long id);
}
