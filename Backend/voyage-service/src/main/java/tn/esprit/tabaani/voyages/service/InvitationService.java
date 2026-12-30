package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.entity.Invitation;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.InvitationRepository;

import java.util.List;

@Service
@Transactional
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final VoyageService voyageService;

    public InvitationService(InvitationRepository invitationRepository, VoyageService voyageService) {
        this.invitationRepository = invitationRepository;
        this.voyageService = voyageService;
    }

    @Transactional(readOnly = true)
    public List<Invitation> findByVoyage(Long voyageId) {
        voyageService.findById(voyageId);
        return invitationRepository.findByVoyageId(voyageId);
    }

    @Transactional(readOnly = true)
    public Invitation findById(Long voyageId, Long invitationId) {
        return invitationRepository.findById(invitationId)
                .filter(i -> i.getVoyage().getId().equals(voyageId))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invitation " + invitationId + " introuvable pour le voyage " + voyageId));
    }

    public Invitation envoyer(Long voyageId, Invitation data) {
        Voyage voyage = voyageService.findById(voyageId);
        if (data.getExpediteurId() == null || data.getDestinataireId() == null) {
            throw new IllegalArgumentException("expediteurId et destinataireId sont obligatoires");
        }
        if (data.getExpediteurId().equals(data.getDestinataireId())) {
            throw new IllegalArgumentException("On ne peut pas s'inviter soi-meme");
        }
        Invitation invitation = new Invitation();
        invitation.setVoyage(voyage);
        invitation.setExpediteurId(data.getExpediteurId());
        invitation.setDestinataireId(data.getDestinataireId());
        invitation.envoyer();                 // statut = EN_ATTENTE
        voyage.getInvitations().add(invitation);
        return invitationRepository.save(invitation);
    }

    public Invitation accepter(Long voyageId, Long invitationId) {
        Invitation invitation = enAttente(voyageId, invitationId);
        invitation.accepter();
        return invitationRepository.save(invitation);
    }

    public Invitation refuser(Long voyageId, Long invitationId) {
        Invitation invitation = enAttente(voyageId, invitationId);
        invitation.refuser();
        return invitationRepository.save(invitation);
    }

    public void delete(Long voyageId, Long invitationId) {
        Invitation invitation = findById(voyageId, invitationId);
        invitation.getVoyage().getInvitations().remove(invitation);
        invitationRepository.delete(invitation);
    }

    private Invitation enAttente(Long voyageId, Long invitationId) {
        Invitation invitation = findById(voyageId, invitationId);
        if (!"EN_ATTENTE".equals(invitation.getStatut())) {
            throw new IllegalStateException("Invitation deja traitee : " + invitation.getStatut());
        }
        return invitation;
    }
}
