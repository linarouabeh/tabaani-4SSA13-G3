package tn.esprit.tabaani.covoiturageservice.services;

import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import java.util.List;

public interface ReservationTrajetService {

    ReservationTrajet ajouter(ReservationTrajet reservation);

    List<ReservationTrajet> lister();

    ReservationTrajet trouverParId(Long id);

    ReservationTrajet modifier(Long id, ReservationTrajet reservation);

    ReservationTrajet confirmerPaiement(Long id, Long paiementId);

    void supprimer(Long id);
}
