package com.exemple.reclamation.service;

import com.exemple.reclamation.client.PaiementClient;
import com.exemple.reclamation.client.UtilisateurClient;
import com.exemple.reclamation.client.VoyageClient;
import com.exemple.reclamation.entity.Reclamation;
import com.exemple.reclamation.repository.ReclamationRepository;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReclamationIntegrationService {

    private final UtilisateurClient utilisateurClient;
    private final VoyageClient voyageClient;
    private final PaiementClient paiementClient;
    private final ReclamationRepository reclamationRepository;

    public ReclamationIntegrationService(
            UtilisateurClient utilisateurClient,
            VoyageClient voyageClient,
            PaiementClient paiementClient,
            ReclamationRepository reclamationRepository) {
        this.utilisateurClient = utilisateurClient;
        this.voyageClient = voyageClient;
        this.paiementClient = paiementClient;
        this.reclamationRepository = reclamationRepository;
    }

    public UtilisateurReclamations findReclamationsByUtilisateur(Long id) {
        Map<String, Object> utilisateur =
                requireRemoteResource(utilisateurClient.findById(id), "Utilisateur");
        List<Reclamation> reclamations = reclamationRepository.findByUtilisateurId(id);
        return new UtilisateurReclamations(utilisateur, reclamations);
    }

    public VoyageReclamations findReclamationsByVoyage(Long id) {
        Map<String, Object> voyage = requireRemoteResource(voyageClient.findById(id), "Voyage");
        List<Reclamation> reclamations = findByReferenceTypes(
                id, List.of("VOYAGE", "VOYAGES", "VOYAGES-SORTIES"));
        return new VoyageReclamations(voyage, reclamations);
    }

    public PaymentReclamations findReclamationsByPaiement(Long id) {
        Map<String, Object> paiement = requireRemoteResource(
                paiementClient.findById(id), "Paiement");
        List<Reclamation> reclamations = findByReferenceTypes(id, List.of("PAIEMENT", "PAIEMENTS"));
        return new PaymentReclamations(paiement, reclamations);
    }

    public ReclamationContext findContext(Long reclamationId) {
        Reclamation reclamation = findReclamation(reclamationId);
        requireVoyageReference(reclamation);

        if (reclamation.getUtilisateurId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "L'identifiant de l'utilisateur est manquant");
        }
        Map<String, Object> utilisateur = requireRemoteResource(
                utilisateurClient.findById(reclamation.getUtilisateurId()), "Utilisateur");
        Map<String, Object> voyage = requireRemoteResource(
                voyageClient.findById(reclamation.getReferenceId()), "Voyage");
        return new ReclamationContext(reclamation, utilisateur, voyage);
    }

    public PaymentReview reviewPayment(Long reclamationId, Long paiementId) {
        Reclamation reclamation = findReclamation(reclamationId);
        requireVoyageReference(reclamation);

        if (paiementId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "L'identifiant du paiement est manquant");
        }
        Map<String, Object> voyage = requireRemoteResource(
                voyageClient.findById(reclamation.getReferenceId()), "Voyage");
        Map<String, Object> paiement = requireRemoteResource(
                paiementClient.findById(paiementId), "Paiement");
        return new PaymentReview(reclamation, voyage, paiement);
    }

    private Map<String, Object> requireRemoteResource(
            Map<String, Object> resource, String resourceName) {
        if (Objects.isNull(resource)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Réponse vide du service distant " + resourceName);
        }
        return resource;
    }

    private List<Reclamation> findByReferenceTypes(Long id, List<String> types) {
        return types.stream()
                .flatMap(type -> reclamationRepository
                        .findByReferenceTypeIgnoreCaseAndReferenceId(type, id)
                        .stream())
                .toList();
    }

    private Reclamation findReclamation(Long id) {
        return reclamationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Réclamation introuvable"));
    }

    private void requireVoyageReference(Reclamation reclamation) {
        String type = reclamation.getReferenceType();
        if (type == null
                || !(type.equalsIgnoreCase("VOYAGE")
                || type.equalsIgnoreCase("VOYAGES")
                || type.equalsIgnoreCase("VOYAGES-SORTIES"))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cette opération nécessite une réclamation liée à un voyage");
        }
        if (reclamation.getReferenceId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La référence du voyage est manquante");
        }
    }

    public record ReclamationContext(
            Reclamation reclamation,
            Map<String, Object> utilisateur,
            Map<String, Object> voyage) {
    }

    public record PaymentReview(
            Reclamation reclamation,
            Map<String, Object> voyage,
            Map<String, Object> paiement) {
    }

    public record UtilisateurReclamations(
            Map<String, Object> utilisateur,
            List<Reclamation> reclamations) {
    }

    public record VoyageReclamations(
            Map<String, Object> voyage,
            List<Reclamation> reclamations) {
    }

    public record PaymentReclamations(
            Map<String, Object> paiement,
            List<Reclamation> reclamations) {
    }
}
