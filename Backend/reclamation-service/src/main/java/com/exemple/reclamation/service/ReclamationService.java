package com.exemple.reclamation.service;

import com.exemple.reclamation.entity.Reclamation;
import com.exemple.reclamation.event.ReclamationEventPublisher;
import com.exemple.reclamation.repository.ReclamationRepository;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class ReclamationService {

    private final ReclamationRepository reclamationRepository;
    private final ReclamationEventPublisher eventPublisher;

    public ReclamationService(
            ReclamationRepository reclamationRepository,
            ReclamationEventPublisher eventPublisher) {
        this.reclamationRepository = reclamationRepository;
        this.eventPublisher = eventPublisher;
    }

    public Reclamation create(Reclamation reclamation) {
        validateReference(reclamation);
        reclamation.setTitre(reclamation.getTitre().trim());
        reclamation.setDescription(reclamation.getDescription().trim());
        if (reclamation.getReferenceType() != null) {
            String referenceType = reclamation.getReferenceType().trim();
            reclamation.setReferenceType(
                    referenceType.isEmpty() ? null : referenceType.toUpperCase(Locale.ROOT));
        }
        reclamation.setId(null);
        reclamation.setDateCreation(null);
        Reclamation saved = reclamationRepository.save(reclamation);
        eventPublisher.reclamationCreated(saved);
        return saved;
    }

    public List<Reclamation> findAll() {
        return reclamationRepository.findAll();
    }

    public List<Reclamation> findByUtilisateurId(Long utilisateurId) {
        if (utilisateurId == null || utilisateurId <= 0) {
            throw new IllegalArgumentException("L'identifiant utilisateur doit être positif");
        }
        return reclamationRepository.findByUtilisateurId(utilisateurId);
    }

    public Optional<Reclamation> findById(Long id) {
        return reclamationRepository.findById(id);
    }

    public Optional<Reclamation> update(Long id, Reclamation updatedReclamation) {
        validateReference(updatedReclamation);
        return reclamationRepository.findById(id).map(reclamation -> {
            Long previousStatusId = reclamation.getStatutId();
            reclamation.setTitre(updatedReclamation.getTitre().trim());
            reclamation.setDescription(updatedReclamation.getDescription().trim());
            if (updatedReclamation.getStatutId() != null) {
                reclamation.setStatutId(updatedReclamation.getStatutId());
            }
            Reclamation saved = reclamationRepository.save(reclamation);
            if (!Objects.equals(previousStatusId, saved.getStatutId())) {
                eventPublisher.reclamationStatusChanged(saved);
            }
            return saved;
        });
    }

    public boolean delete(Long id) {
        Optional<Reclamation> existing = reclamationRepository.findById(id);
        if (existing.isEmpty()) {
            return false;
        }

        reclamationRepository.deleteById(id);
        eventPublisher.reclamationDeleted(existing.get());
        return true;
    }

    private void validateReference(Reclamation reclamation) {
        boolean hasType = reclamation.getReferenceType() != null
                && !reclamation.getReferenceType().isBlank();
        boolean hasId = reclamation.getReferenceId() != null;
        if (hasType != hasId) {
            throw new IllegalArgumentException(
                    "Le type et l'identifiant de référence doivent être renseignés ensemble");
        }
    }
}
