
package tn.esprit.tabaani.lieux.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.tabaani.lieux.dto.DossierModerationResponse;
import tn.esprit.tabaani.lieux.services.ModerationPhotoService;

@RestController
@RequestMapping("/api/moderation-photos")
public class ModerationPhotoController {

    private final ModerationPhotoService moderationService;

    public ModerationPhotoController(
            ModerationPhotoService moderationService
    ) {
        this.moderationService = moderationService;
    }

    // Consulter un dossier par son identifiant

    @GetMapping("/{dossierId}")
    public ResponseEntity<DossierModerationResponse>
    consulterDossier(
            @PathVariable Long dossierId
    ) {

        return ResponseEntity.ok(
                moderationService.consulterDossier(dossierId)
        );
    }

    // Consulter le dossier associé à une photo

    @GetMapping("/photo/{photoId}")
    public ResponseEntity<DossierModerationResponse>
    consulterDossierParPhoto(
            @PathVariable Long photoId
    ) {

        return ResponseEntity.ok(
                moderationService.consulterDossierParPhoto(
                        photoId
                )
        );
    }
}
