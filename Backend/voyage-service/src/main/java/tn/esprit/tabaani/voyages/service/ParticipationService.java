package tn.esprit.tabaani.voyages.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.config.RabbitMQConfig;
import tn.esprit.tabaani.voyages.entity.Participation;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.messaging.EvenementPublisher;
import tn.esprit.tabaani.voyages.messaging.Evenements;
import tn.esprit.tabaani.voyages.repository.ParticipationRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@Transactional
public class ParticipationService {

    /** Statuts qui occupent une place dans le voyage. */
    public static final List<String> PLACES_OCCUPEES = List.of("INSCRIT", "CONFIRME");

    /** F5 : delai pour payer apres une promotion depuis la liste d'attente. */
    private static final int DELAI_PAIEMENT_HEURES = 24;

    private final ParticipationRepository participationRepository;
    private final VoyageService voyageService;
    private final BudgetService budgetService;
    private final EvenementPublisher publisher;

    public ParticipationService(ParticipationRepository participationRepository,
                                VoyageService voyageService,
                                BudgetService budgetService,
                                EvenementPublisher publisher) {
        this.participationRepository = participationRepository;
        this.voyageService = voyageService;
        this.budgetService = budgetService;
        this.publisher = publisher;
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

    /** Inscription. F5 : si le voyage est complet, l'inscrit passe en liste d'attente. */
    public Participation inscrire(Long voyageId, Participation data) {
        Voyage voyage = voyageService.findById(voyageId);
        if (data.getUtilisateurId() == null) {
            throw new IllegalArgumentException("utilisateurId est obligatoire");
        }
        if (participationRepository.existsByVoyageIdAndUtilisateurId(voyageId, data.getUtilisateurId())) {
            throw new IllegalStateException("Cet utilisateur est deja inscrit a ce voyage");
        }
        Participation participation = new Participation();
        participation.setVoyage(voyage);
        participation.setUtilisateurId(data.getUtilisateurId());

        long placesOccupees = participationRepository.countByVoyageIdAndStatutIn(voyageId, PLACES_OCCUPEES);
        if (placesOccupees >= voyage.getNombrePlaces()) {
            participation.setStatut("EN_ATTENTE");            // F5 : liste d'attente
            log.info("Voyage {} complet : utilisateur {} en liste d'attente", voyageId, data.getUtilisateurId());
        } else {
            participation.inscrire();                         // statut = INSCRIT
        }
        voyage.getParticipations().add(participation);
        return participationRepository.save(participation);
    }

    /** Confirmation apres paiement. F6 : recalcul du prix et remboursement de la difference. */
    public Participation confirmer(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        if (!"INSCRIT".equals(participation.getStatut())) {
            throw new IllegalStateException("Seule une participation INSCRIT peut etre confirmee");
        }
        Voyage voyage = participation.getVoyage();
        participation.setStatut("CONFIRME");
        participation.setMontantPaye(voyage.getPrix());
        participation.setDateLimitePaiement(null);
        participationRepository.save(participation);

        recalculerPrix(voyage);
        return participation;
    }

    /** Annulation. F5 : si une place se libere, le premier de la liste d'attente est promu. */
    public Participation annuler(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        if ("ANNULE".equals(participation.getStatut())) {
            throw new IllegalStateException("Participation deja annulee");
        }
        boolean liberaitUnePlace = PLACES_OCCUPEES.contains(participation.getStatut());
        participation.annulerParticipation();
        participationRepository.save(participation);

        if (liberaitUnePlace) {
            promouvoirSuivant(participation.getVoyage());
        }
        return participation;
    }

    public void delete(Long voyageId, Long participationId) {
        Participation participation = findById(voyageId, participationId);
        participation.getVoyage().getParticipations().remove(participation);
        participationRepository.delete(participation);
    }

    // ===================== F5 : liste d'attente intelligente =====================

    /** Le premier de la liste d'attente recoit la place et un delai pour payer. */
    public Optional<Participation> promouvoirSuivant(Voyage voyage) {
        Optional<Participation> suivant = participationRepository
                .findByVoyageIdAndStatutOrderByDateInscriptionAsc(voyage.getId(), "EN_ATTENTE")
                .stream().findFirst();

        suivant.ifPresent(p -> {
            p.inscrire();
            p.setDateLimitePaiement(LocalDateTime.now().plusHours(DELAI_PAIEMENT_HEURES));
            participationRepository.save(p);
            publisher.publier(RabbitMQConfig.RK_PARTICIPATION_PROMUE, new Evenements.ParticipationPromue(
                    voyage.getId(), p.getId(), p.getUtilisateurId(), voyage.getPrix(), p.getDateLimitePaiement()));
            log.info("Participation {} promue depuis la liste d'attente (voyage {})", p.getId(), voyage.getId());
        });
        if (suivant.isEmpty()) {
            log.info("Place liberee sur le voyage {} mais liste d'attente vide", voyage.getId());
        }
        return suivant;
    }

    /** Recu de Paiements (paiement.expire) : la place passe automatiquement au suivant. */
    public void expirerPaiement(Long voyageId, Long participationId) {
        Participation p = findById(voyageId, participationId);
        if (!"INSCRIT".equals(p.getStatut())) {
            log.info("paiement.expire ignore : participation {} est {}", participationId, p.getStatut());
            return;
        }
        p.setStatut("EXPIRE");
        p.setDateLimitePaiement(null);
        participationRepository.save(p);
        log.info("Paiement expire pour la participation {} -> place liberee", participationId);
        promouvoirSuivant(p.getVoyage());
    }

    // ============ F6 : "plus on est nombreux, moins on paie" ============

    private void recalculerPrix(Voyage voyage) {
        int confirmes = (int) participationRepository.countByVoyageIdAndStatut(voyage.getId(), "CONFIRME");
        BigDecimal ancienPrix = voyage.getPrix();
        BigDecimal nouveauPrix = budgetService.prixJusteParPersonne(voyage, confirmes);

        if (nouveauPrix.compareTo(ancienPrix) >= 0) {
            log.info("Voyage {} : {} confirmes, prix inchange ({} TND, prix juste {} TND)",
                    voyage.getId(), confirmes, ancienPrix, nouveauPrix);
            return;
        }

        voyage.setPrix(nouveauPrix);
        List<Evenements.RemboursementDemande> remboursements = new ArrayList<>();
        for (Participation p : participationRepository.findByVoyageIdAndStatut(voyage.getId(), "CONFIRME")) {
            if (p.getMontantPaye() != null && p.getMontantPaye().compareTo(nouveauPrix) > 0) {
                remboursements.add(new Evenements.RemboursementDemande(
                        p.getId(), p.getUtilisateurId(), p.getMontantPaye().subtract(nouveauPrix)));
                p.setMontantPaye(nouveauPrix);
            }
        }
        publisher.publier(RabbitMQConfig.RK_VOYAGE_PRIX_REDUIT, new Evenements.VoyagePrixReduit(
                voyage.getId(), ancienPrix, nouveauPrix, confirmes, remboursements));
        log.info("Voyage {} : prix {} -> {} TND, {} remboursement(s) demande(s)",
                voyage.getId(), ancienPrix, nouveauPrix, remboursements.size());
    }
}
