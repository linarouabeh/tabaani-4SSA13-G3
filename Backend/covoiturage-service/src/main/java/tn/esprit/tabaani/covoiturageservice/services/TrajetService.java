package tn.esprit.tabaani.covoiturageservice.services;

import tn.esprit.tabaani.covoiturageservice.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import java.time.LocalDateTime;
import java.util.List;

public interface TrajetService {

    Trajet ajouter(Trajet trajet);

    List<Trajet> lister();

    Trajet trouverParId(Long id);

    Trajet modifier(Long id, Trajet trajet);

    void supprimer(Long id);

    /**
     * Recherche des trajets disponibles pour un creneau donne (F3,
     * consommee par Lieux & Decouverte). Retourne un contrat DTO strict,
     * jamais les entites JPA.
     */
    List<TrajetDisponibleDto> rechercherDisponibles(String depart, String destination,
                                                   LocalDateTime departMin, LocalDateTime arriveeMax);
}
