package tn.esprit.tabaani.covoiturageservice.services;

import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import java.util.List;

public interface TrajetService {

    Trajet ajouter(Trajet trajet);

    List<Trajet> lister();

    Trajet trouverParId(Long id);

    Trajet modifier(Long id, Trajet trajet);

    void supprimer(Long id);
}
