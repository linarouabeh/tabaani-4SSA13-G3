package com.exemple.reclamation.controller;

import com.exemple.reclamation.entity.Reclamation;
import com.exemple.reclamation.dto.ReclamationRequest;
import com.exemple.reclamation.dto.ReclamationResponse;
import com.exemple.reclamation.service.ReclamationIntegrationService;
import com.exemple.reclamation.service.ReclamationService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reclamations")
@Tag(name = "Réclamations", description = "Création, consultation, modification et suppression")
public class ReclamationController {

    private final ReclamationService reclamationService;
    private final ReclamationIntegrationService integrationService;

    public ReclamationController(
            ReclamationService reclamationService,
            ReclamationIntegrationService integrationService) {
        this.reclamationService = reclamationService;
        this.integrationService = integrationService;
    }

    @PostMapping
    @Operation(summary = "Créer une réclamation")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Réclamation créée"),
        @ApiResponse(responseCode = "400", description = "Données invalides")
    })
    public ResponseEntity<ReclamationResponse> create(
            @Valid @RequestBody ReclamationRequest request) {
        Reclamation createdReclamation = reclamationService.create(request.toEntity());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ReclamationResponse.from(createdReclamation));
    }

    @GetMapping
    @Operation(summary = "Lister les réclamations")
    @ApiResponse(responseCode = "200", description = "Liste des réclamations")
    public ResponseEntity<List<ReclamationResponse>> findAll() {
        return ResponseEntity.ok(reclamationService.findAll().stream()
                .map(ReclamationResponse::from)
                .toList());
    }

    @GetMapping("/utilisateur/{utilisateurId}")
    @Operation(summary = "Lister les réclamations associées à un utilisateur")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Réclamations de l'utilisateur"),
        @ApiResponse(responseCode = "400", description = "Identifiant utilisateur invalide")
    })
    public ResponseEntity<List<ReclamationResponse>> findByUtilisateurId(
            @PathVariable Long utilisateurId) {
        return ResponseEntity.ok(reclamationService.findByUtilisateurId(utilisateurId).stream()
                .map(ReclamationResponse::from)
                .toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une réclamation")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Réclamation trouvée"),
        @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    public ResponseEntity<ReclamationResponse> findById(@PathVariable Long id) {
        return reclamationService.findById(id)
                .map(ReclamationResponse::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Réclamation introuvable"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier le contenu d'une réclamation")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Réclamation mise à jour"),
        @ApiResponse(responseCode = "400", description = "Données invalides"),
        @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    public ResponseEntity<ReclamationResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ReclamationRequest request) {
        return reclamationService.update(id, request.toEntity())
                .map(ReclamationResponse::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Réclamation introuvable"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une réclamation")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Réclamation supprimée"),
        @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!reclamationService.delete(id)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Réclamation introuvable");
        }

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/integrations/utilisateurs/{id}")
    public ResponseEntity<ReclamationIntegrationService.UtilisateurReclamations>
            findReclamationsByUtilisateur(@PathVariable Long id) {
        return ResponseEntity.ok(integrationService.findReclamationsByUtilisateur(id));
    }

    @GetMapping("/integrations/voyages/{id}")
    public ResponseEntity<ReclamationIntegrationService.VoyageReclamations>
            findReclamationsByVoyage(@PathVariable Long id) {
        return ResponseEntity.ok(integrationService.findReclamationsByVoyage(id));
    }

    @GetMapping("/integrations/paiements/{id}")
    public ResponseEntity<ReclamationIntegrationService.PaymentReclamations>
            findReclamationsByPaiement(@PathVariable Long id) {
        return ResponseEntity.ok(integrationService.findReclamationsByPaiement(id));
    }

    @GetMapping("/{id}/context")
    public ResponseEntity<ReclamationIntegrationService.ReclamationContext> findContext(
            @PathVariable Long id) {
        return ResponseEntity.ok(integrationService.findContext(id));
    }

    @GetMapping("/{id}/payment-review")
    public ResponseEntity<ReclamationIntegrationService.PaymentReview> reviewPayment(
            @PathVariable Long id,
            @RequestParam Long paiementId) {
        return ResponseEntity.ok(integrationService.reviewPayment(id, paiementId));
    }
}
