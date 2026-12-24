package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.esprit.tabaani.covoiturageservice.producer.JournalTrajet;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent.Type;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.StatutReservation;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.ReservationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.ReservationTrajetService;

import feign.FeignException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.tabaani.covoiturageservice.clients.PaiementClient;
import tn.esprit.tabaani.covoiturageservice.dto.PaiementDto;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReservationTrajetServiceImpl implements ReservationTrajetService {

    private static final List<StatutReservation> STATUTS_ACTIFS =
            List.of(StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE);

    private final ReservationTrajetRepository reservationRepository;
    private final TrajetRepository trajetRepository;
    private final JournalTrajet journal;

    private final PaiementClient paiements;
    private final TransactionTemplate transaction;

    public ReservationTrajetServiceImpl(ReservationTrajetRepository reservationRepository,
                                        TrajetRepository trajetRepository, JournalTrajet journal,
                                        PaiementClient paiements, TransactionTemplate transaction) {
        this.paiements = paiements;
        this.transaction = transaction;
        this.journal = journal;
        this.reservationRepository = reservationRepository;
        this.trajetRepository = trajetRepository;
    }

    @Override
    @Transactional
    public ReservationTrajet ajouter(ReservationTrajet reservation) {
        if (reservation.getId() != null || reservation.getStatut() == StatutReservation.ANNULEE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nouvelle réservation invalide");
        }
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
        verifierOuverture(trajet);

        reservation.setMontantAttendu(trajet.getPrixParPlace());
        reservation.setPaiementId(null);
        if (trajet.getPrixParPlace().signum() == 0 && reservation.getStatut() == StatutReservation.CONFIRMEE) {
            confirmerPlace(trajet);
        } else {
            reservation.setStatut(StatutReservation.EN_ATTENTE);
        }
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
        ReservationTrajet existante = verrouiller(id);

        // Verrou pessimiste sur le trajet concerné
        Trajet trajet = trajetRepository.findByIdForUpdate(existante.getTrajet().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable"));

        // Le passager ne peut changer que vers un passager sans réservation active
        Long passagerId = reservation.getPassagerId() != null
                ? reservation.getPassagerId()
                : existante.getPassagerId();

        StatutReservation ancien = existante.getStatut();
        StatutReservation nouveau = reservation.getStatut() != null
                ? reservation.getStatut()
                : ancien;

        if (existante.getPaiementId() != null && (!passagerId.equals(existante.getPassagerId())
                || (nouveau != ancien && nouveau != StatutReservation.ANNULEE))) {
            throw conflit("Une reservation payee peut seulement etre annulee");
        }
        if (STATUTS_ACTIFS.contains(nouveau) && (ancien == StatutReservation.ANNULEE
                || !passagerId.equals(existante.getPassagerId()))
                && reservationRepository.existsByTrajet_IdAndPassagerIdAndStatutIn(
                        trajet.getId(), passagerId, STATUTS_ACTIFS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Réservation active déjà présente");
        }
        if (ancien == StatutReservation.ANNULEE && nouveau == StatutReservation.EN_ATTENTE) {
            verifierOuverture(trajet);
        }
        if (nouveau == StatutReservation.CONFIRMEE && ancien != StatutReservation.CONFIRMEE) {
            if (existante.getMontantAttendu() == null || existante.getMontantAttendu().signum() != 0) {
                throw conflit("Confirmation par paiement obligatoire ou tarif historique inconnu");
            }
            verifierOuverture(trajet);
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
        ReservationTrajet existante = verrouiller(id);

        // L'annulation d'une réservation confirmée libère la place
        if (existante.getStatut() == StatutReservation.CONFIRMEE) {
            Trajet trajet = trajetRepository.findByIdForUpdate(existante.getTrajet().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Trajet introuvable"));
            libererPlace(trajet);
        }

        if (existante.getPaiementId() != null) {
            // Conserver la preuve d'utilisation, même après annulation.
            existante.setStatut(StatutReservation.ANNULEE);
        } else {
            reservationRepository.delete(existante);
        }
    }

    /** Décrémente les places et marque le trajet COMPLET si plus de place. */
    private void confirmerPlace(Trajet trajet) {
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() - 1);
        if (trajet.getPlacesDisponibles() == 0) {
            trajet.setStatut(StatutTrajet.COMPLET);
        }
        journal.enregistrer(trajet, Type.DISPONIBILITE_MODIFIEE);
    }

    /** Incrémente les places et rouvre le trajet PROGRAMME si nécessaire. */
    private void libererPlace(Trajet trajet) {
        trajet.setPlacesDisponibles(trajet.getPlacesDisponibles() + 1);
        if (trajet.getStatut() == StatutTrajet.COMPLET) {
            trajet.setStatut(StatutTrajet.PROGRAMME);
        }
        journal.enregistrer(trajet, Type.DISPONIBILITE_MODIFIEE);
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ReservationTrajet confirmerPaiement(Long id, Long paiementId) {
        if (paiementId == null || paiementId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "paiementId positif obligatoire");
        }
        // Projection scalaire pour ne pas garder une entité périmée dans le contexte JPA web.
        var etat = reservationRepository.findEtatById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation introuvable"));
        if (etat.getStatut() == StatutReservation.CONFIRMEE && paiementId.equals(etat.getPaiementId())) {
            return transaction.execute(status -> confirmerSousVerrou(id, paiementId, null));
        }
        if (etat.getStatut() != StatutReservation.EN_ATTENTE || etat.getPaiementId() != null) {
            throw conflit("Reservation non en attente");
        }

        PaiementDto paiement;
        try {
            paiement = paiements.obtenir(paiementId);
        } catch (FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Paiement introuvable", ex);
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Paiements indisponible", ex);
        }
        if (paiement == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Reponse Paiements vide");
        }
        try {
            return transaction.execute(status -> confirmerSousVerrou(id, paiementId, paiement));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            if (reservationRepository.existsByPaiementId(paiementId)) {
                throw conflit("Paiement deja utilise");
            }
            throw ex;
        }
    }

    private ReservationTrajet confirmerSousVerrou(Long id, Long paiementId, PaiementDto p) {
        var r = verrouiller(id);
        if (r.getStatut() == StatutReservation.CONFIRMEE && paiementId.equals(r.getPaiementId())) {
            return r;
        }
        if (r.getStatut() != StatutReservation.EN_ATTENTE || r.getPaiementId() != null || p == null) {
            throw conflit("Reservation non en attente");
        }
        if (reservationRepository.existsByPaiementId(paiementId)) {
            throw conflit("Paiement deja utilise");
        }
        if (!"COMPLETED".equals(p.status())) {
            throw conflit("Paiement non valide");
        }
        if (!paiementId.equals(p.id()) || !id.equals(p.reservationId())
                || p.tripId() == null || !p.tripId().equals(r.getTrajetId())) {
            throw conflit("References de paiement incorrectes");
        }
        if (p.payerId() == null || !p.payerId().equals(r.getPassagerId())) {
            throw conflit("Payeur different du passager");
        }
        if (r.getMontantAttendu() == null || r.getMontantAttendu().signum() <= 0
                || p.amount() == null || p.amount().compareTo(r.getMontantAttendu()) != 0
                || !"TND".equals(p.currency())) {
            throw conflit("Montant ou devise incorrects ou tarif inconnu");
        }
        var trajet = trajetRepository.findByIdForUpdate(r.getTrajetId())
                .orElseThrow(() -> conflit("Trajet introuvable"));
        verifierOuverture(trajet);
        r.setPaiementId(paiementId);
        r.setStatut(StatutReservation.CONFIRMEE);
        confirmerPlace(trajet);
        return r;
    }

    private ResponseStatusException conflit(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ReservationTrajet verrouiller(Long id) {
        return reservationRepository.verrouiller(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation introuvable"));
    }

    private void verifierOuverture(Trajet trajet) {
        if (trajet.getStatut() != StatutTrajet.PROGRAMME || trajet.getPlacesDisponibles() == null
                || trajet.getPlacesDisponibles() <= 0 || trajet.getDateDepart() == null
                || !trajet.getDateDepart().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trajet non ouvert aux réservations");
        }
    }
}
