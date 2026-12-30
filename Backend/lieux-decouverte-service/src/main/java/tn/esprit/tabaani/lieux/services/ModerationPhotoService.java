package tn.esprit.tabaani.lieux.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import tn.esprit.tabaani.lieux.dto.PhotoSignaleeEvent;
import tn.esprit.tabaani.lieux.dto.DossierModerationResponse;
import tn.esprit.tabaani.lieux.entities.DossierModeration;
import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.entities.SignalementPhoto;
import tn.esprit.tabaani.lieux.repositories.DossierModerationRepository;
import tn.esprit.tabaani.lieux.repositories.SignalementPhotoRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;

import java.util.List;
import java.time.LocalDateTime;

@Service
public class ModerationPhotoService {

    private final PhotoRepository photoRepository;

    private final DossierModerationRepository dossierRepository;

    private final SignalementPhotoRepository signalementRepository;

    public ModerationPhotoService(
            PhotoRepository photoRepository,
            DossierModerationRepository dossierRepository,
            SignalementPhotoRepository signalementRepository
    ) {
        this.photoRepository = photoRepository;
        this.dossierRepository = dossierRepository;
        this.signalementRepository = signalementRepository;
    }

    // F5 - Traitement transactionnel d'un événement RabbitMQ

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean traiterPhotoSignalee(
            PhotoSignaleeEvent event
    ) {

        validerEvenement(event);

        // Première vérification de l'idempotence
        // Évite un verrouillage inutile pour les doublons

        if (estDejaTraite(event)) {
            return false;
        }

        // Verrouillage pessimiste de la photo

        Photo photo = photoRepository
                .findByIdForUpdate(event.photoId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Photo introuvable : "
                                        + event.photoId()
                        )
                );

        // Deuxième vérification après acquisition du verrou
        // Protège contre les traitements concurrents
        // concernant la même photo

        if (estDejaTraite(event)) {
            return false;
        }

        // Rechercher ou créer le dossier de modération

        DossierModeration dossier = dossierRepository
                .findByPhoto_Id(photo.getId())
                .orElseGet(() ->
                        dossierRepository.save(
                                new DossierModeration(
                                        photo,
                                        LocalDateTime.now()
                                )
                        )
                );

        // Créer le nouveau signalement

        SignalementPhoto signalement =
                new SignalementPhoto(
                        event.eventId(),
                        event.reclamationId(),
                        dossier,
                        event.motif(),
                        event.dateSignalement()
                );

        signalementRepository.save(signalement);

        // Incrémenter le compteur

        dossier.setNombreSignalements(
                dossier.getNombreSignalements() + 1
        );

        // Conserver la date du signalement le plus récent

        if (dossier.getNombreSignalements() == 1
                || event.dateSignalement().isAfter(
                dossier.getDateDernierSignalement()
        )) {

            dossier.setDateDernierSignalement(
                    event.dateSignalement()
            );
        }

        dossierRepository.save(dossier);

        return true;
    }

    // Vérification de l'idempotence

    private boolean estDejaTraite(
            PhotoSignaleeEvent event
    ) {

        return signalementRepository.existsByEventId(
                event.eventId()
        ) || signalementRepository.existsByReclamationId(
                event.reclamationId()
        );
    }

    // Consulter un dossier par son identifiant

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public DossierModerationResponse consulterDossier(
            Long dossierId
    ) {

        validerIdentifiant(dossierId, "dossierId");

        DossierModeration dossier = dossierRepository
                .findById(dossierId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Dossier de modération introuvable"
                        )
                );

        return convertirEnDto(dossier);
    }

    // Consulter le dossier associé à une photo

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public DossierModerationResponse consulterDossierParPhoto(
            Long photoId
    ) {

        validerIdentifiant(photoId, "photoId");

        DossierModeration dossier = dossierRepository
                .findByPhoto_Id(photoId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Aucun dossier pour cette photo"
                        )
                );

        return convertirEnDto(dossier);
    }

    // Validation des identifiants REST

    private void validerIdentifiant(
            Long id,
            String nom
    ) {

        if (id == null || id <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    nom + " invalide"
            );
        }
    }

    // Conversion manuelle vers DTO

    private DossierModerationResponse convertirEnDto(
            DossierModeration dossier
    ) {

        List<DossierModerationResponse.SignalementDto>
                signalements = signalementRepository
                .findByDossier_IdOrderByDateSignalementAsc(
                        dossier.getId()
                )
                .stream()
                .map(s ->
                        new DossierModerationResponse.SignalementDto(
                                s.getEventId(),
                                s.getReclamationId(),
                                s.getMotif(),
                                s.getDateSignalement()
                        )
                )
                .toList();

        return new DossierModerationResponse(
                dossier.getId(),
                dossier.getPhoto().getId(),
                dossier.getPhoto().getLieu().getId(),
                dossier.getPhoto().getUrl(),
                dossier.getNombreSignalements(),
                dossier.getStatut(),
                dossier.getDateCreation(),
                dossier.getDateDernierSignalement(),
                signalements
        );
    }

    // Validation de l'événement RabbitMQ

    private void validerEvenement(
            PhotoSignaleeEvent event
    ) {

        if (event == null) {

            throw new IllegalArgumentException(
                    "Événement obligatoire"
            );
        }

        if (event.eventId() == null
                || event.eventId().isBlank()
                || event.eventId().length() > 255) {

            throw new IllegalArgumentException(
                    "eventId invalide"
            );
        }

        if (!"PHOTO_SIGNALEE".equals(
                event.typeEvenement()
        )) {

            throw new IllegalArgumentException(
                    "Type d'événement invalide"
            );
        }

        if (event.reclamationId() == null
                || event.reclamationId() <= 0) {

            throw new IllegalArgumentException(
                    "reclamationId invalide"
            );
        }

        if (event.photoId() == null
                || event.photoId() <= 0) {

            throw new IllegalArgumentException(
                    "photoId invalide"
            );
        }

        if (event.dateSignalement() == null) {

            throw new IllegalArgumentException(
                    "Date du signalement obligatoire"
            );
        }

        if (event.motif() != null
                && event.motif().length() > 2000) {

            throw new IllegalArgumentException(
                    "Motif trop long"
            );
        }
    }
}