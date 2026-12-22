package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.StatutReservation;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.ReservationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.ReservationTrajetService;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReservationTrajetServiceImpl implements ReservationTrajetService {

    private static final List<StatutReservation> STATUTS_ACTIFS =
            List.of(StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE);

    private final ReservationTrajetRepository reservationRepository;
    private final TrajetRepository trajetRepository;

    public ReservationTrajetServiceImpl(ReservationTrajetRepository reservationRepository,
                                        TrajetRepository trajetRepository) {
        this.reservationRepository = reservationRepository;
        this.trajetRepository = trajetRepository;
    }

    @Override
    @Transactional
    public ReservationTrajet ajouter(ReservationTrajet reservation) {
        if (reservation.getTrajet() == null || reservation.getTrajet().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Trajet obligatoire : envoyer {\"trajet\": {\"id\": <id>}}");
        }
        if (reservation.getPassagerId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passager obligatoire (passagerId)");
        }

        // Verrou pessimiste sur le trajet : évite les sur-réservations simultanées
        Trajet trajet = trajetRepository.findByIdForUpdate(reservation.getTrajet().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable"));

        // Un étudiant ne peut pas avoir deux réservations actives sur le même trajet
        if (reservationRepository.existsByTrajet_IdAndPassagerIdAndStatutIn(
                trajet.getId(), reservation.getPassagerId(), STATUTS_ACTIFS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce passager possede deja une reservation active sur ce trajet");
        }

        // Un trajet complet, annulé ou terminé ne peut plus recevoir de réservation
        if (trajet.getStatut() != StatutTrajet.PROGRAMME) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Trajet non ouvert aux reservations (statut : " + trajet.getStatut() + ")");
        }

        StatutReservation statut = reservation.getStatut() == null
                ? StatutReservation.EN_ATTENTE
                : reservation.getStatut();

        // Une réservation confirmée occupe une place
        if (statut == StatutReservation.CONFIRMEE) {
            confirmerPlace(trajet);
        }

        reservation.setStatut(statut);
        reservation.setTrajet(trajet);
        if (reservation.getDateReservation() == null) {
            reservation.setDateReservation(LocalDateTime.now());
        }

        return reservationRepository.save(reservation);
    }

    @Override
    public List<ReservationTrajet> lister() {
        return reservationRepository.findAll();
    }

    @Override
    public ReservationTrajet trouverParId(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Reservation introuvable"));
    }

    @Override
    @Transactional
    public ReservationTrajet modifier(Long id, ReservationTrajet reservation) {
        ReservationTrajet existante = trouverParId(id);

        // Verrou pessimiste sur le trajet concerné
        Trajet trajet = trajetRepository.findByIdForUpdate(existante.getTrajet().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable"));

        // Le passager ne peut changer que vers un passager sans réservation active
        Long passagerId = reservation.getPassagerId() != null
                ? reservation.getPassagerId()
                : existante.getPassagerId();
        if (!passagerId.equals(existante.getPassagerId())
                && reservationRepository.existsByTrajet_IdAndPassagerIdAndStatutIn(
                        trajet.getId(), passagerId, STATUTS_ACTIFS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce passager possede deja une reservation active sur ce trajet");
        }

        StatutReservation ancien = existante.getStatut();
        StatutReservation nouveau = reservation.getStatut() != null
                ? reservation.getStatut()
                : ancien;

        if (nouveau == StatutReservation.CONFIRMEE && ancien != StatutReservation.CONFIRMEE) {
            // Nouvelle confirmation : occupe une place
            if (trajet.getStatut() != StatutTrajet.PROGRAMME) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Trajet non ouvert aux reservations (statut : " + trajet.getStatut() + ")");
            }
            confirmerPlace(trajet);
        } else if (nouveau != StatutReservation.CONFIRMEE && ancien == StatutReservation.CONFIRMEE) {
            // Annulation ou dé-confirmation : libère la place
            libererPlace(trajet);
        }

        existante.setPassagerId(passagerId);
        existante.setStatut(nouveau);

        return reservationRepository.save(existante);
    }

    @Override
    @Transactional
    public void supprimer(Long id) {
        ReservationTrajet existante = trouverParId(id);

        // L'annulation d'une réservation confirmée libère la place
        if (existante.getStatut() == StatutReservation.CONFIRMEE) {
            Trajet trajet = trajetRepository.findByIdForUpdate(existante.getTrajet().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Trajet introuvable"));
            libererPlace(trajet);
        }

        reservationRepository.delete(existante);
    }

    /** Décrémente les places et marque le trajet COMPLET si plus de place. */
    private void confirmerPlace(Trajet trajet) {
        if (trajet.getPlacesDisponibles() == null || trajet.getPlacesDisponibles() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Trajet complet : aucune place disponible");
        }
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() - 1);
        if (trajet.getPlacesDisponibles() == 0) {
            trajet.setStatut(StatutTrajet.COMPLET);
        }
        trajetRepository.save(trajet);
    }

    /** Incrémente les places et rouvre le trajet PROGRAMME si nécessaire. */
    private void libererPlace(Trajet trajet) {
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() + 1);
        if (trajet.getStatut() == StatutTrajet.COMPLET) {
            trajet.setStatut(StatutTrajet.PROGRAMME);
        }
        trajetRepository.save(trajet);
    }
}
