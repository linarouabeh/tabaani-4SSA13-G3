package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.dto.DecisionRequest;
import tn.esprit.tabaani.voyages.entity.ValidationPedagogique;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.ValidationPedagogiqueRepository;

@Service
@Transactional
public class ValidationPedagogiqueService {

    private final ValidationPedagogiqueRepository validationRepository;
    private final VoyageService voyageService;

    public ValidationPedagogiqueService(ValidationPedagogiqueRepository validationRepository,
                                        VoyageService voyageService) {
        this.validationRepository = validationRepository;
        this.voyageService = voyageService;
    }

    @Transactional(readOnly = true)
    public ValidationPedagogique findByVoyage(Long voyageId) {
        voyageService.findById(voyageId);
        return validationRepository.findByVoyageId(voyageId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucune validation pour le voyage " + voyageId));
    }

    /** L'organisateur demande la validation d'une sortie pedagogique. */
    public ValidationPedagogique demander(Long voyageId) {
        Voyage voyage = voyageService.findById(voyageId);
        if (!"SORTIE_PEDAGOGIQUE".equals(voyage.getType())) {
            throw new IllegalStateException("Seule une sortie pedagogique necessite une validation");
        }
        if (validationRepository.findByVoyageId(voyageId).isPresent()) {
            throw new IllegalStateException("Une validation existe deja pour ce voyage");
        }
        ValidationPedagogique validation = new ValidationPedagogique();
        validation.setVoyage(voyage);
        validation.setDecision("EN_ATTENTE");
        voyage.setValidationPedagogique(validation);
        return validationRepository.save(validation);
    }

    public ValidationPedagogique valider(Long voyageId, DecisionRequest decision) {
        ValidationPedagogique validation = enAttente(voyageId, decision);
        validation.valider();
        return validationRepository.save(validation);
    }

    public ValidationPedagogique refuser(Long voyageId, DecisionRequest decision) {
        ValidationPedagogique validation = enAttente(voyageId, decision);
        validation.refuser();
        return validationRepository.save(validation);
    }

    public void delete(Long voyageId) {
        ValidationPedagogique validation = findByVoyage(voyageId);
        validation.getVoyage().setValidationPedagogique(null);
        validationRepository.delete(validation);
    }

    private ValidationPedagogique enAttente(Long voyageId, DecisionRequest decision) {
        ValidationPedagogique validation = findByVoyage(voyageId);
        if (!"EN_ATTENTE".equals(validation.getDecision())) {
            throw new IllegalStateException("Decision deja prise : " + validation.getDecision());
        }
        if (decision == null || decision.enseignantId() == null) {
            throw new IllegalArgumentException("enseignantId est obligatoire");
        }
        validation.setEnseignantId(decision.enseignantId());
        validation.setCommentaire(decision.commentaire());
        return validation;
    }
}
