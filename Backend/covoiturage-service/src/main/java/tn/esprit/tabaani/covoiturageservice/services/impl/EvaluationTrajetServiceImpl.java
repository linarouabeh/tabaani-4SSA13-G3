package tn.esprit.tabaani.covoiturageservice.services.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.entities.EvaluationTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.StatutReservation;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.EvaluationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.ReservationTrajetRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.EvaluationTrajetService;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EvaluationTrajetServiceImpl implements EvaluationTrajetService {

    private final EvaluationTrajetRepository evaluationRepository;
    private final TrajetRepository trajetRepository;
    private final ReservationTrajetRepository reservationRepository;

    public EvaluationTrajetServiceImpl(EvaluationTrajetRepository evaluationRepository,
                                        TrajetRepository trajetRepository,
                                        ReservationTrajetRepository reservationRepository) {
        this.evaluationRepository = evaluationRepository;
        this.trajetRepository = trajetRepository;
        this.reservationRepository = reservationRepository;
    }

    @Override
    public EvaluationTrajet ajouter(EvaluationTrajet evaluation) {
        if (evaluation.getTrajet() == null || evaluation.getTrajet().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Trajet obligatoire : envoyer {\"trajet\": {\"id\": <id>}}");
        }
        if (evaluation.getAuteurId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Auteur obligatoire (auteurId)");
        }
        validerNote(evaluation.getNote());

        // Vérification de la présence de l'entité associée avant affectation
        Trajet trajet = trajetRepository.findById(evaluation.getTrajet().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Trajet introuvable"));

        // Seul un passager ayant réellement effectué le trajet peut l'évaluer
        if (trajet.getStatut() != StatutTrajet.TERMINE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un trajet termine peut etre evalue");
        }
        if (!reservationRepository.existsByTrajet_IdAndPassagerIdAndStatut(
                trajet.getId(), evaluation.getAuteurId(), StatutReservation.CONFIRMEE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Seul un passager ayant effectue le trajet peut l'evaluer");
        }

        evaluation.setTrajet(trajet);
        if (evaluation.getDateEvaluation() == null) {
            evaluation.setDateEvaluation(LocalDateTime.now());
        }

        return evaluationRepository.save(evaluation);
    }

    @Override
    public List<EvaluationTrajet> lister() {
        return evaluationRepository.findAll();
    }

    @Override
    public EvaluationTrajet trouverParId(Long id) {
        return evaluationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Evaluation introuvable"));
    }

    @Override
    public EvaluationTrajet modifier(Long id, EvaluationTrajet evaluation) {
        EvaluationTrajet existante = trouverParId(id);

        // Seuls la note et le commentaire sont modifiables :
        // l'auteur et le trajet définissent l'identité de l'évaluation
        validerNote(evaluation.getNote());
        existante.setNote(evaluation.getNote());
        existante.setCommentaire(evaluation.getCommentaire());

        return evaluationRepository.save(existante);
    }

    @Override
    public void supprimer(Long id) {
        EvaluationTrajet existante = trouverParId(id);
        evaluationRepository.delete(existante);
    }

    /** Une note est obligatoirement comprise entre 1 et 5. */
    private void validerNote(Integer note) {
        if (note == null || note < 1 || note > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Note invalide : elle doit etre comprise entre 1 et 5");
        }
    }
}
