package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.covoiturageservice.producer.JournalTrajet;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent.Type;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.covoiturageservice.entities.Conducteur;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.producer.TrajetProducer;
import tn.esprit.tabaani.covoiturageservice.repositories.ConducteurRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.EvaluationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.ReservationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.TrajetService;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class TrajetServiceImpl implements TrajetService {

    private final TrajetRepository trajetRepository;
    private final ConducteurRepository conducteurRepository;
    private final ReservationTrajetRepository reservationRepository;
    private final EvaluationTrajetRepository evaluationRepository;
    private final TrajetProducer trajetProducer;
    private final JournalTrajet journal;

    public TrajetServiceImpl(TrajetRepository trajetRepository,
                              ConducteurRepository conducteurRepository,
                              ReservationTrajetRepository reservationRepository,
                              EvaluationTrajetRepository evaluationRepository,
                              TrajetProducer trajetProducer, JournalTrajet journal) {
        this.journal = journal;
        this.trajetProducer = trajetProducer;
        this.trajetRepository = trajetRepository;
        this.conducteurRepository = conducteurRepository;
        this.reservationRepository = reservationRepository;
        this.evaluationRepository = evaluationRepository;
    }

    @Override
    @Transactional
    public Trajet ajouter(Trajet trajet) {
        if (trajet.getId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Id interdit à la création");
        }
        // Validation des données obligatoires
        if (trajet.getConducteur() == null || trajet.getConducteur().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Conducteur obligatoire : envoyer {\"conducteur\": {\"id\": <id>}}");
        }
        if (trajet.getStatut() == null) trajet.setStatut(StatutTrajet.PROGRAMME);
        if (trajet.getStatut() != StatutTrajet.PROGRAMME) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un nouveau trajet doit être programmé");
        }
        validerDonnees(trajet);

        // Vérification de la présence de l'entité associée avant affectation
        Conducteur conducteur = conducteurRepository.findById(trajet.getConducteur().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conducteur introuvable"));
        trajet.setConducteur(conducteur);

        Trajet enregistre = trajetRepository.save(trajet);
        journal.enregistrer(enregistre, Type.TRAJET_CREE);
        publierApresCommit(enregistre.getDepart(), enregistre.getDestination());
        return enregistre;
    }

    private void publierApresCommit(String depart, String destination) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            // Sans transaction englobante, Spring Data a déjà validé save().
            trajetProducer.publier(depart, destination);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                trajetProducer.publier(depart, destination);
            }
        });
    }

    @Override
    public List<Trajet> lister() {
        return trajetRepository.findAll();
    }

    @Override
    public Trajet trouverParId(Long id) {
        return trajetRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable"));
    }

    @Override
    @Transactional
    public Trajet modifier(Long id, Trajet trajet) {
        Trajet existant = verrouiller(id);
        var avant = transport(existant);
        StatutTrajet ancien = existant.getStatut();
        if (trajet.getStatut() == null) trajet.setStatut(ancien);

        // Le conducteur ne peut être changé que vers un conducteur existant
        if (trajet.getConducteur() != null && trajet.getConducteur().getId() != null) {
            Conducteur conducteur = conducteurRepository.findById(trajet.getConducteur().getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Conducteur introuvable"));
            existant.setConducteur(conducteur);
        }

        validerDonnees(trajet);

        existant.setDepart(trajet.getDepart());
        existant.setDestination(trajet.getDestination());
        existant.setDateDepart(trajet.getDateDepart());
        existant.setDateArriveeEstimee(trajet.getDateArriveeEstimee());
        existant.setPlacesDisponibles(trajet.getPlacesDisponibles());
        existant.setPrixParPlace(trajet.getPrixParPlace());
        if (trajet.getStatut() != null) {
            existant.setStatut(trajet.getStatut());
        }

        if (!avant.equals(transport(existant))) {
            Type type = ancien != StatutTrajet.ANNULE && existant.getStatut() == StatutTrajet.ANNULE
                    ? Type.TRAJET_ANNULE : Type.TRAJET_MODIFIE;
            journal.enregistrer(existant, type);
        }
        return existant;
    }

    private List<?> transport(Trajet t) {
        return java.util.Arrays.asList(t.getConducteurId(), t.getDepart(), t.getDestination(),
                t.getDateDepart(), t.getDateArriveeEstimee(), t.getPlacesDisponibles(),
                t.getPrixParPlace().stripTrailingZeros(), t.getStatut());
    }

    private Trajet verrouiller(Long id) {
        return trajetRepository.findByIdForUpdate(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Trajet introuvable"));
    }

    @Override
    @Transactional
    public void supprimer(Long id) {
        Trajet existant = verrouiller(id);

        // Conflit métier : ne pas supprimer un trajet encore référencé
        if (reservationRepository.existsByTrajet_Id(id) || evaluationRepository.existsByTrajet_Id(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer : ce trajet possède des réservations ou des évaluations");
        }

        journal.enregistrer(existant, Type.TRAJET_SUPPRIME);
        trajetRepository.delete(existant);
    }

    /** Validations communes a l'ajout et a la modification. */
    private void validerDonnees(Trajet trajet) {
        if (trajet.getDepart() == null || trajet.getDepart().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Depart obligatoire");
        }
        if (trajet.getDestination() == null || trajet.getDestination().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Destination obligatoire");
        }
        if (trajet.getDateDepart() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Date de depart obligatoire");
        }
        // L'arrivee estimee est optionnelle, mais si elle est fournie elle doit
        // etre posterieure au depart.
        if (trajet.getDateArriveeEstimee() != null
                && !trajet.getDateArriveeEstimee().isAfter(trajet.getDateDepart())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Date d'arrivee estimee invalide : elle doit etre posterieure au depart");
        }
        if (trajet.getStatut() == StatutTrajet.PROGRAMME && !trajet.getDateDepart().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Départ futur obligatoire");
        }
        Integer places = trajet.getPlacesDisponibles();
        if (places == null || places < 0 || (places == 0 && trajet.getStatut() == StatutTrajet.PROGRAMME)
                || (places > 0 && trajet.getStatut() == StatutTrajet.COMPLET)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Places incompatibles avec le statut");
        }
        if (trajet.getPrixParPlace() == null || trajet.getPrixParPlace().signum() < 0
                || trajet.getPrixParPlace().stripTrailingZeros().scale() > 2
                || trajet.getPrixParPlace().compareTo(new java.math.BigDecimal("100000000")) >= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Prix par place obligatoire (positif ou nul)");
        }
    }

    /**
     * Recherche des trajets disponibles pour un creneau (F3).
     *
     * Regles : villes comparees sans casse ni espaces parasites ; seuls les
     * trajets PROGRAMME avec au moins une place libre sont retenus ; le depart
     * doit etre posterieur ou egal a departMin ; l'arrivee estimee doit etre
     * renseignee et au plus egale a arriveeMax (un trajet sans arrivee connue
     * est exclu) ; les resultats sont tries par prix croissant puis par heure
     * d'arrivee croissante. Le nombre de places retenu est celui de l'entite,
     * deja coherent avec les reservations confirmees : aucune place n'est
     * decomptee une seconde fois ici, l'endpoint est purement consultatif.
     */
    @Override
    public List<TrajetDisponibleDto> rechercherDisponibles(String depart, String destination,
                                                           LocalDateTime departMin, LocalDateTime arriveeMax) {
        String villeDepart = depart == null ? "" : depart.trim();
        String villeDestination = destination == null ? "" : destination.trim();
        if (villeDepart.isEmpty() || villeDestination.isEmpty() || departMin == null || arriveeMax == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parametres invalides : depart, destination, departMin et arriveeMax sont obligatoires");
        }
        if (!arriveeMax.isAfter(departMin)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parametres invalides : arriveeMax doit etre posterieur a departMin");
        }

        return trajetRepository.findByStatutAndPlacesDisponiblesGreaterThan(StatutTrajet.PROGRAMME, 0).stream()
                .filter(t -> t.getDepart().trim().equalsIgnoreCase(villeDepart)
                        && t.getDestination().trim().equalsIgnoreCase(villeDestination))
                .filter(t -> !t.getDateDepart().isBefore(departMin))
                .filter(t -> t.getDateArriveeEstimee() != null
                        && !t.getDateArriveeEstimee().isAfter(arriveeMax))
                .sorted(Comparator.comparing(Trajet::getPrixParPlace)
                        .thenComparing(Trajet::getDateArriveeEstimee))
                .map(this::versDto)
                .toList();
    }

    /** Projection stricte vers le contrat TrajetDisponibleDto. */
    private TrajetDisponibleDto versDto(Trajet t) {
        return new TrajetDisponibleDto(
                t.getId(),
                t.getDepart(),
                t.getDestination(),
                t.getDateDepart(),
                t.getDateArriveeEstimee(),
                t.getPlacesDisponibles(),
                t.getPrixParPlace(),
                t.getStatut()
        );
    }
}
