package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.entities.Conducteur;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.ConducteurRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.EvaluationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.ReservationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.TrajetService;

import java.util.List;

@Service
public class TrajetServiceImpl implements TrajetService {

    private final TrajetRepository trajetRepository;
    private final ConducteurRepository conducteurRepository;
    private final ReservationTrajetRepository reservationRepository;
    private final EvaluationTrajetRepository evaluationRepository;

    public TrajetServiceImpl(TrajetRepository trajetRepository,
                              ConducteurRepository conducteurRepository,
                              ReservationTrajetRepository reservationRepository,
                              EvaluationTrajetRepository evaluationRepository) {
        this.trajetRepository = trajetRepository;
        this.conducteurRepository = conducteurRepository;
        this.reservationRepository = reservationRepository;
        this.evaluationRepository = evaluationRepository;
    }

    @Override
    public Trajet ajouter(Trajet trajet) {
        // Validation des données obligatoires
        if (trajet.getConducteur() == null || trajet.getConducteur().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Conducteur obligatoire : envoyer {\"conducteur\": {\"id\": <id>}}");
        }
        validerDonnees(trajet);

        // Vérification de la présence de l'entité associée avant affectation
        Conducteur conducteur = conducteurRepository.findById(trajet.getConducteur().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Conducteur introuvable"));
        trajet.setConducteur(conducteur);

        if (trajet.getStatut() == null) {
            trajet.setStatut(StatutTrajet.PROGRAMME);
        }

        return trajetRepository.save(trajet);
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
    public Trajet modifier(Long id, Trajet trajet) {
        Trajet existant = trouverParId(id);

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
        existant.setPlacesDisponibles(trajet.getPlacesDisponibles());
        existant.setPrixParPlace(trajet.getPrixParPlace());
        if (trajet.getStatut() != null) {
            existant.setStatut(trajet.getStatut());
        }

        return trajetRepository.save(existant);
    }

    @Override
    public void supprimer(Long id) {
        Trajet existant = trouverParId(id);

        // Conflit métier : ne pas supprimer un trajet encore référencé
        if (reservationRepository.existsByTrajet_Id(id) || evaluationRepository.existsByTrajet_Id(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer : ce trajet possède des réservations ou des évaluations");
        }

        trajetRepository.delete(existant);
    }

    /** Validations communes à l'ajout et à la modification. */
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
        if (trajet.getPlacesDisponibles() == null || trajet.getPlacesDisponibles() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Places disponibles obligatoires (au moins 1)");
        }
        if (trajet.getPrixParPlace() == null || trajet.getPrixParPlace().signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Prix par place obligatoire (positif ou nul)");
        }
    }
}
