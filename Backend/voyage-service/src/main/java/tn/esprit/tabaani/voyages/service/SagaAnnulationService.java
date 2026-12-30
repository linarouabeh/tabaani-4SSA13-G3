package tn.esprit.tabaani.voyages.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.config.RabbitMQConfig;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.SagaStatutResponse;
import tn.esprit.tabaani.voyages.entity.Participation;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.messaging.EvenementPublisher;
import tn.esprit.tabaani.voyages.messaging.Evenements;
import tn.esprit.tabaani.voyages.repository.ParticipationRepository;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * F7 - Annulation avec compensation (saga choregraphiee).
 * 1. Voyages publie voyage.annule (Paiements rembourse, Covoiturage annule les trajets)
 * 2. Paiements renvoie remboursement.effectue pour chaque participant
 * 3. Quand tout le monde est rembourse, le voyage passe en CLOTURE (voyage.cloture)
 */
@Slf4j
@Service
@Transactional
public class SagaAnnulationService {

    private static final String EN_ATTENTE = "REMBOURSEMENT_EN_ATTENTE";
    private static final String REMBOURSE = "REMBOURSE";

    private final VoyageRepository voyageRepository;
    private final ParticipationRepository participationRepository;
    private final EvenementPublisher publisher;

    public SagaAnnulationService(VoyageRepository voyageRepository,
                                 ParticipationRepository participationRepository,
                                 EvenementPublisher publisher) {
        this.voyageRepository = voyageRepository;
        this.participationRepository = participationRepository;
        this.publisher = publisher;
    }

    public SagaStatutResponse lancer(Long voyageId) {
        Voyage voyage = trouver(voyageId);
        if (List.of("ANNULE", "ANNULATION_EN_COURS", "CLOTURE").contains(voyage.getStatut())) {
            throw new IllegalStateException("Voyage deja annule (statut " + voyage.getStatut() + ")");
        }

        List<Evenements.RemboursementDemande> remboursements = new ArrayList<>();
        for (Participation p : participationRepository.findByVoyageId(voyageId)) {
            boolean aPaye = "CONFIRME".equals(p.getStatut())
                    && p.getMontantPaye() != null && p.getMontantPaye().signum() > 0;
            if (aPaye) {
                p.setStatut(EN_ATTENTE);
                p.setRembourse(false);
                remboursements.add(new Evenements.RemboursementDemande(p.getId(), p.getUtilisateurId(), p.getMontantPaye()));
            } else if (!List.of("ANNULE", "EXPIRE", REMBOURSE).contains(p.getStatut())) {
                p.annulerParticipation();             // pas de paiement : simple annulation
            }
        }

        voyage.setStatut(remboursements.isEmpty() ? "CLOTURE" : "ANNULATION_EN_COURS");
        publisher.publier(RabbitMQConfig.RK_VOYAGE_ANNULE,
                new Evenements.VoyageAnnule(voyageId, voyage.getTitre(), remboursements));
        if (remboursements.isEmpty()) {
            publisher.publier(RabbitMQConfig.RK_VOYAGE_CLOTURE, new Evenements.VoyageCloture(voyageId, 0));
        }
        log.info("Saga d'annulation du voyage {} lancee : {} remboursement(s) attendu(s)", voyageId, remboursements.size());
        return statut(voyageId);
    }

    /** Recu de Paiements (remboursement.effectue). Idempotent : un doublon est ignore. */
    public void confirmerRemboursement(Long voyageId, Long participationId) {
        Participation p = participationRepository.findById(participationId)
                .filter(x -> x.getVoyage().getId().equals(voyageId))
                .orElseThrow(() -> new ResourceNotFoundException("Participation " + participationId + " introuvable"));
        if (!EN_ATTENTE.equals(p.getStatut())) {
            log.info("remboursement.effectue ignore : participation {} est {}", participationId, p.getStatut());
            return;
        }
        p.setStatut(REMBOURSE);
        p.setRembourse(true);
        participationRepository.save(p);

        long restants = participationRepository.countByVoyageIdAndStatut(voyageId, EN_ATTENTE);
        log.info("Participation {} remboursee, reste {} remboursement(s) pour le voyage {}", participationId, restants, voyageId);
        if (restants == 0) {
            Voyage voyage = trouver(voyageId);
            voyage.setStatut("CLOTURE");
            int total = (int) participationRepository.countByVoyageIdAndStatut(voyageId, REMBOURSE);
            publisher.publier(RabbitMQConfig.RK_VOYAGE_CLOTURE, new Evenements.VoyageCloture(voyageId, total));
            log.info("Voyage {} CLOTURE : tous les participants ont ete rembourses", voyageId);
        }
    }

    @Transactional(readOnly = true)
    public SagaStatutResponse statut(Long voyageId) {
        Voyage voyage = trouver(voyageId);
        List<Long> enAttente = participationRepository.findByVoyageIdAndStatut(voyageId, EN_ATTENTE)
                .stream().map(Participation::getId).toList();
        int rembourses = (int) participationRepository.countByVoyageIdAndStatut(voyageId, REMBOURSE);
        return new SagaStatutResponse(voyageId, voyage.getStatut(), rembourses + enAttente.size(), rembourses, enAttente);
    }

    private Voyage trouver(Long voyageId) {
        return voyageRepository.findById(voyageId)
                .orElseThrow(() -> new ResourceNotFoundException("Voyage introuvable : " + voyageId));
    }
}
