
package tn.esprit.tabaani.lieux.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;
import tn.esprit.tabaani.lieux.repositories.DossierModerationRepository;
import java.net.URI;
import java.util.List;

@Service
@Transactional
public class PhotoService {

    private final PhotoRepository photoRepository;
    private final LieuRepository lieuRepository;
    private final DossierModerationRepository dossierRepository;

    public PhotoService(
            PhotoRepository photoRepository,
            LieuRepository lieuRepository,
            DossierModerationRepository dossierRepository
    ) {
        this.photoRepository = photoRepository;
        this.lieuRepository = lieuRepository;
        this.dossierRepository = dossierRepository;
    }

    // ==========================================
    // CREATE
    // ==========================================

    public PhotoDto ajouterPhoto(
            Long lieuId,
            String url,
            String legende
    ) {

        String urlValidee = validerUrl(url);
        validerLegende(legende);

        Lieu lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Lieu introuvable."
                        ));

        Photo photo = new Photo();
        photo.setLieu(lieu);
        photo.setUrl(urlValidee);
        photo.setLegende(legende);

        return versDto(enregistrer(photo));
    }

    // ==========================================
    // READ ALL
    // ==========================================

    @Transactional(readOnly = true)
    public List<PhotoDto> afficherPhotos(Long lieuId) {

        if (!lieuRepository.existsById(lieuId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Lieu introuvable."
            );
        }

        return photoRepository
                .findByLieu_IdOrderByIdAsc(lieuId)
                .stream()
                .map(this::versDto)
                .toList();
    }

    // ==========================================
    // READ BY ID
    // ==========================================

    @Transactional(readOnly = true)
    public PhotoDto afficherPhoto(
            Long lieuId,
            Long photoId
    ) {

        Photo photo = photoRepository
                .findByIdAndLieu_Id(photoId, lieuId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Photo introuvable pour ce lieu."
                        ));

        return versDto(photo);
    }

    // ==========================================
    // UPDATE
    // ==========================================

    public PhotoDto modifierPhoto(
            Long lieuId,
            Long photoId,
            String url,
            String legende
    ) {

        String urlValidee = validerUrl(url);
        validerLegende(legende);

        Photo photo = trouverPhotoAvecVerrou(
                lieuId,
                photoId
        );

        // F5 - Protection de la photo signalée
        if (!urlValidee.equals(photo.getUrl())
                && dossierRepository.existsByPhoto_Id(photoId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de modifier l'URL d'une photo "
                            + "possédant un dossier de modération."
            );
        }

        photo.setUrl(urlValidee);
        photo.setLegende(legende);

        return versDto(enregistrer(photo));
    }

    // ==========================================
    // DELETE
    // ==========================================

    public void supprimerPhoto(
            Long lieuId,
            Long photoId
    ) {

        Photo photo = trouverPhotoAvecVerrou(
                lieuId,
                photoId
        );

        // F5 - Protection du dossier de modération
        if (dossierRepository.existsByPhoto_Id(photoId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette photo possède un dossier de modération "
                            + "et ne peut pas être supprimée."
            );
        }

        try {

            photoRepository.delete(photo);
            photoRepository.flush();

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette photo possède des dépendances.",
                    e
            );
        }
    }

    // ==========================================
    // VERROUILLAGE PESSIMISTE
    // ==========================================

    private Photo trouverPhotoAvecVerrou(
            Long lieuId,
            Long photoId
    ) {

        Photo photo = photoRepository
                .findByIdForUpdate(photoId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Photo introuvable pour ce lieu."
                        ));

        if (!lieuId.equals(photo.getLieu().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Photo introuvable pour ce lieu."
            );
        }

        return photo;
    }

    // ==========================================
    // ENREGISTREMENT
    // ==========================================

    private Photo enregistrer(Photo photo) {

        try {

            return photoRepository.saveAndFlush(photo);

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Conflit lors de l'enregistrement de la photo.",
                    e
            );
        }
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    private String validerUrl(String url) {

        if (url == null || url.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'URL de la photo est obligatoire."
            );
        }

        if (url.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'URL ne doit pas dépasser 255 caractères."
            );
        }

        String urlNormalisee = url.trim();

        try {

            URI uri = URI.create(urlNormalisee);

            if (uri.getHost() == null
                    || (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme()))) {

                throw new IllegalArgumentException("URL invalide");
            }

        } catch (IllegalArgumentException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'URL doit être une URL HTTP ou HTTPS valide."
            );
        }

        return urlNormalisee;
    }

    private void validerLegende(String legende) {

        if (legende != null && legende.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La légende ne doit pas dépasser 255 caractères."
            );
        }
    }

    // ==========================================
    // CONVERSION MANUELLE DTO
    // ==========================================

    private PhotoDto versDto(Photo photo) {

        return new PhotoDto(
                photo.getId(),
                photo.getUrl(),
                photo.getLegende()
        );
    }

    public record PhotoDto(
            Long id,
            String url,
            String legende
    ) {}
}
