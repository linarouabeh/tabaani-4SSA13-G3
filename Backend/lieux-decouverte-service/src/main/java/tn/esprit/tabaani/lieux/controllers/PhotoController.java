package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/lieux/{lieuId}/photos")
public class PhotoController {

    private final PhotoRepository photoRepository;
    private final LieuRepository lieuRepository;

    public PhotoController(
            PhotoRepository photoRepository,
            LieuRepository lieuRepository) {
        this.photoRepository = photoRepository;
        this.lieuRepository = lieuRepository;
    }

    @GetMapping
    public List<PhotoDto> afficherPhotos(@PathVariable("lieuId") Long lieuId) {
        if (!lieuRepository.existsById(lieuId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Lieu introuvable."
            );
        }

        return photoRepository.findByLieu_IdOrderByIdAsc(lieuId)
                .stream()
                .map(this::versDto)
                .toList();
    }

    @GetMapping("/{photoId}")
    public PhotoDto afficherPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId) {
        return versDto(trouverPhoto(lieuId, photoId));
    }

    @PostMapping
    public ResponseEntity<PhotoDto> ajouterPhoto(
            @PathVariable("lieuId") Long lieuId,
            @Valid @RequestBody PhotoRequest demande) {

        var lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Lieu introuvable."
                ));

        Photo photo = new Photo();
        photo.setLieu(lieu);
        photo.setUrl(demande.url().trim());
        photo.setLegende(demande.legende());

        Photo enregistree = photoRepository.save(photo);

        URI emplacement = URI.create(
                "/api/lieux/" + lieuId + "/photos/" + enregistree.getId()
        );

        return ResponseEntity.created(emplacement).body(versDto(enregistree));
    }

    @PutMapping("/{photoId}")
    public PhotoDto modifierPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId,
            @Valid @RequestBody PhotoRequest demande) {

        Photo photo = trouverPhoto(lieuId, photoId);
        photo.setUrl(demande.url().trim());
        photo.setLegende(demande.legende());

        return versDto(photoRepository.save(photo));
    }

    @DeleteMapping("/{photoId}")
    public ResponseEntity<Void> supprimerPhoto(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("photoId") Long photoId) {

        Photo photo = trouverPhoto(lieuId, photoId);
        photoRepository.delete(photo);

        return ResponseEntity.noContent().build();
    }

    private Photo trouverPhoto(Long lieuId, Long photoId) {
        return photoRepository.findByIdAndLieu_Id(photoId, lieuId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Photo introuvable pour ce lieu."
                ));
    }

    private PhotoDto versDto(Photo photo) {
        return new PhotoDto(photo.getId(), photo.getUrl(), photo.getLegende());
    }

    public record PhotoRequest(
            @NotBlank @Size(max = 255) String url,
            @Size(max = 255) String legende
    ) {}

    public record PhotoDto(Long id, String url, String legende) {}
}