
package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.services.PhotoService;
import tn.esprit.tabaani.lieux.services.PhotoService.PhotoDto;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/lieux/{lieuId}/photos")
public class PhotoController {

    private final PhotoService photoService;

    public PhotoController(PhotoService photoService) {
        this.photoService = photoService;
    }

    // READ ALL
    @GetMapping
    public List<PhotoDto> afficherPhotos(
            @PathVariable("lieuId") Long lieuId
    ) {
        return photoService.afficherPhotos(lieuId);
    }

    // READ BY ID
    @GetMapping("/{photoId}")
    public PhotoDto afficherPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId
    ) {
        return photoService.afficherPhoto(lieuId, photoId);
    }

    // CREATE
    @PostMapping
    public ResponseEntity<PhotoDto> ajouterPhoto(
            @PathVariable("lieuId") Long lieuId,
            @Valid @RequestBody PhotoRequest demande
    ) {

        PhotoDto photo = photoService.ajouterPhoto(
                lieuId,
                demande.url(),
                demande.legende()
        );

        URI emplacement = URI.create(
                "/api/lieux/" + lieuId
                        + "/photos/" + photo.id()
        );

        return ResponseEntity
                .created(emplacement)
                .body(photo);
    }

    // UPDATE
    @PutMapping("/{photoId}")
    public PhotoDto modifierPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId,
            @Valid @RequestBody PhotoRequest demande
    ) {

        return photoService.modifierPhoto(
                lieuId,
                photoId,
                demande.url(),
                demande.legende()
        );
    }

    // DELETE
    @DeleteMapping("/{photoId}")
    public ResponseEntity<Void> supprimerPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId
    ) {

        photoService.supprimerPhoto(lieuId, photoId);

        return ResponseEntity.noContent().build();
    }

    // DTO de la requête
    public record PhotoRequest(
            @NotBlank @Size(max = 255) String url,
            @Size(max = 255) String legende
    ) {}
}
