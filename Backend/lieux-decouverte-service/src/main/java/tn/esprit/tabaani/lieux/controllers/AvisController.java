package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.services.AvisService;
import tn.esprit.tabaani.lieux.services.AvisService.AvisDto;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/lieux/{lieuId}/avis")
public class AvisController {

    private final AvisService avisService;

    public AvisController(AvisService avisService) {
        this.avisService = avisService;
    }

    // ==========================================
    // READ ALL
    // ==========================================

    @GetMapping
    public List<AvisDto> afficherAvisDuLieu(
            @PathVariable("lieuId") Long lieuId
    ) {

        return avisService.afficherAvisDuLieu(lieuId);
    }

    // ==========================================
    // READ BY ID
    // ==========================================

    @GetMapping("/{avisId}")
    public AvisDto afficherAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId
    ) {

        return avisService.afficherAvis(lieuId, avisId);
    }

    // ==========================================
    // CREATE
    // ==========================================

    @PostMapping
    public ResponseEntity<AvisDto> ajouterAvis(
            @PathVariable("lieuId") Long lieuId,
            @Valid @RequestBody CreationAvisRequest demande
    ) {

        AvisDto avis = avisService.ajouterAvis(
                lieuId,
                demande.note(),
                demande.commentaire(),
                demande.auteurId()
        );

        URI emplacement = URI.create(
                "/api/lieux/" + lieuId
                        + "/avis/" + avis.id()
        );

        return ResponseEntity
                .created(emplacement)
                .body(avis);
    }

    // ==========================================
    // UPDATE
    // ==========================================

    @PutMapping("/{avisId}")
    public AvisDto modifierAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId,
            @Valid @RequestBody ModificationAvisRequest demande
    ) {

        return avisService.modifierAvis(
                lieuId,
                avisId,
                demande.note(),
                demande.commentaire()
        );
    }

    // ==========================================
    // DELETE
    // ==========================================

    @DeleteMapping("/{avisId}")
    public ResponseEntity<Void> supprimerAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId
    ) {

        avisService.supprimerAvis(lieuId, avisId);

        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // DTO DE CREATION
    // ==========================================

    public record CreationAvisRequest(

            @NotNull
            @Min(1)
            @Max(5)
            Integer note,

            @NotBlank
            @Size(max = 255)
            String commentaire,

            @NotBlank
            @Size(max = 255)
            String auteurId

    ) {}

    // ==========================================
    // DTO DE MODIFICATION
    // ==========================================

    public record ModificationAvisRequest(

            @NotNull
            @Min(1)
            @Max(5)
            Integer note,

            @NotBlank
            @Size(max = 255)
            String commentaire

    ) {}
}