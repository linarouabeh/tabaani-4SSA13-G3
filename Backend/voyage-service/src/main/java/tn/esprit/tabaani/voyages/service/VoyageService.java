package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.entity.ValidationPedagogique;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class VoyageService {

    private final VoyageRepository voyageRepository;

    public VoyageService(VoyageRepository voyageRepository) {
        this.voyageRepository = voyageRepository;
    }

    @Transactional(readOnly = true)
    public List<Voyage> findAll() {
        return voyageRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Voyage findById(Long id) {
        return voyageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Voyage " + id + " introuvable"));
    }

    public Voyage create(Voyage voyage) {
        voyage.setId(null);
        // les sous-elements se creent via leurs propres endpoints
        voyage.setEtapes(new ArrayList<>());
        voyage.setParticipations(new ArrayList<>());
        voyage.setInvitations(new ArrayList<>());
        voyage.setValidationPedagogique(null);
        verifier(voyage);
        voyage.creer();                       // statut = BROUILLON
        return voyageRepository.save(voyage);
    }

    public Voyage update(Long id, Voyage data) {
        Voyage voyage = findById(id);
        voyage.setTitre(data.getTitre());
        voyage.setDescription(data.getDescription());
        voyage.setImageUrl(data.getImageUrl());
        voyage.setDestination(data.getDestination());
        voyage.setDateDepart(data.getDateDepart());
        voyage.setDateRetour(data.getDateRetour());
        voyage.setNombrePlaces(data.getNombrePlaces());
        voyage.setPrix(data.getPrix());
        voyage.setType(data.getType());
        voyage.setOrganisateurId(data.getOrganisateurId());
        verifier(voyage);
        return voyageRepository.save(voyage);
    }

    public void delete(Long id) {
        voyageRepository.delete(findById(id));   // cascade : etapes, participations, invitations, validation
    }

    public Voyage publier(Long id) {
        Voyage voyage = findById(id);
        if ("ANNULE".equals(voyage.getStatut())) {
            throw new IllegalStateException("Un voyage annule ne peut pas etre publie");
        }
        if ("SORTIE_PEDAGOGIQUE".equals(voyage.getType())) {
            ValidationPedagogique validation = voyage.getValidationPedagogique();
            if (validation == null || !"VALIDEE".equals(validation.getDecision())) {
                throw new IllegalStateException(
                        "Une sortie pedagogique doit etre validee par un enseignant avant publication");
            }
        }
        voyage.publier();
        return voyageRepository.save(voyage);
    }

    public Voyage annuler(Long id) {
        Voyage voyage = findById(id);
        if ("ANNULE".equals(voyage.getStatut())) {
            throw new IllegalStateException("Voyage deja annule");
        }
        voyage.annuler();
        return voyageRepository.save(voyage);
    }

    private void verifier(Voyage voyage) {
        if (voyage.getNombrePlaces() != null && voyage.getNombrePlaces() <= 0) {
            throw new IllegalArgumentException("Le nombre de places doit etre superieur a 0");
        }
        if (voyage.getDateDepart() != null && voyage.getDateRetour() != null
                && voyage.getDateRetour().isBefore(voyage.getDateDepart())) {
            throw new IllegalArgumentException("La date de retour doit etre apres la date de depart");
        }
    }
}
