package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.entity.Participation;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.ParticipationRepository;

import java.util.List;

@Service
@Transactional
public class ParticipationService {

    private final ParticipationRepository participationRepository;
    private final VoyageService voyageService;

    public ParticipationService(ParticipationRepository participationRepository, VoyageService voyageService) {
        this.participationRepository = participationRepository;
        this.voyageService = voyageService;
    }

    @Transactional(readOnly = true)
    public List<Participation> findByVoyage(Long voyageId) {
        voyageService.findById(voyageId);
        return participationRepository.findByVoyageId(voyageId);
    }

    @Transactional(readOnly = true)
    public Participation findById(Long voyageId, Long participationId) {
        return participationRepository.findById(participationId)
                .filter(p -> p.getVoyage().getId().equals(voyageId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Participation " + participationId + " introuvable pour le voyage " + voyageId));
    }

    /** Inscription avec controle des places. */
    public Participation inscrire(Long voyageId, Participation data) {
        Voyage voyage = voyageService.findById(voyageId);
        if (data.getUtilisateurId() == null) {
            throw new IllegalArgumentException("utilisateurId est obligatoire");
        }
        if (participationRepository.existsByVoyageIdAndUtilisateurId(voyageId, data.getUtilisateurId())) {
            throw new IllegalStateException("Cet utilisateur est deja inscrit a ce voyage");
        }
        long placesOccupees = participationRepository.countByVoyageIdAndStatutNot(voyageId, "ANNULE");
        if (placesOccupees >= voyage.getNombrePlaces()) {
            throw new IllegalStateException("Plus de places disponibles pour ce voyage");
        }
        Participation participation = new Participation();
        participation.setVoyage(voyage);
        participation.setUtilisateurId(data.getUtilisateurId());
        participation.inscrire();             // statut = INSCRIT
        voyage.getParticipations().add(participation);
        return participationRepository.save(participation);
    }

    /** Simule la confirmation apres paiement. */
    public Participation confirmer(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        if (!"INSCRIT".equals(participation.getStatut())) {
            throw new IllegalStateException("Seule une participation INSCRIT peut etre confirmee");
        }
        participation.setStatut("CONFIRME");
        return participationRepository.save(participation);
    }

    public Participation annuler(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        if ("ANNULE".equals(participation.getStatut())) {
            throw new IllegalStateException("Participation deja annulee");
        }
        participation.annulerParticipation();
        return participationRepository.save(participation);
    }

    public void delete(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        participation.getVoyage().getParticipations().remove(participation);
        participationRepository.delete(participation);
    }
}
