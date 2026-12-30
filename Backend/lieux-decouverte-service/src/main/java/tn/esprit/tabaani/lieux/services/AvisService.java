package tn.esprit.tabaani.lieux.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.entities.Avis;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.repositories.AvisRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class AvisService {

    private final AvisRepository avisRepository;
    private final LieuRepository lieuRepository;

    public AvisService(
            AvisRepository avisRepository,
            LieuRepository lieuRepository
    ) {
        this.avisRepository = avisRepository;
        this.lieuRepository = lieuRepository;
    }

    // ==========================================
    // CREATE
    // ==========================================

    public AvisDto ajouterAvis(
            Long lieuId,
            Integer note,
            String commentaire,
            String auteurId
    ) {

        validerNote(note);
        validerCommentaire(commentaire);
        validerAuteur(auteurId);

        Lieu lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Lieu introuvable."
                        ));

        Avis avis = new Avis();

        avis.setLieu(lieu);
        avis.setNote(note);
        avis.setCommentaire(commentaire.trim());
        avis.setAuteurId(auteurId.trim());
        avis.setDateCreation(LocalDateTime.now());

        return versDto(enregistrer(avis));
    }

    // ==========================================
    // READ ALL
    // ==========================================

    @Transactional(readOnly = true)
    public List<AvisDto> afficherAvisDuLieu(Long lieuId) {

        if (!lieuRepository.existsById(lieuId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Lieu introuvable."
            );
        }

        return avisRepository
                .findByLieu_IdOrderByIdAsc(lieuId)
                .stream()
                .map(this::versDto)
                .toList();
    }

    // ==========================================
    // READ BY ID
    // ==========================================

    @Transactional(readOnly = true)
    public AvisDto afficherAvis(
            Long lieuId,
            Long avisId
    ) {

        return versDto(trouverAvis(lieuId, avisId));
    }

    // ==========================================
    // UPDATE
    // ==========================================

    public AvisDto modifierAvis(
            Long lieuId,
            Long avisId,
            Integer note,
            String commentaire
    ) {

        validerNote(note);
        validerCommentaire(commentaire);

        Avis avis = trouverAvis(lieuId, avisId);

        avis.setNote(note);
        avis.setCommentaire(commentaire.trim());

        return versDto(enregistrer(avis));
    }

    // ==========================================
    // DELETE
    // ==========================================

    public void supprimerAvis(
            Long lieuId,
            Long avisId
    ) {

        Avis avis = trouverAvis(lieuId, avisId);

        try {

            avisRepository.delete(avis);
            avisRepository.flush();

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Impossible de supprimer cet avis.",
                    e
            );
        }
    }

    // ==========================================
    // RECHERCHE
    // ==========================================

    private Avis trouverAvis(
            Long lieuId,
            Long avisId
    ) {

        return avisRepository
                .findByIdAndLieu_Id(avisId, lieuId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Avis introuvable pour ce lieu."
                        ));
    }

    // ==========================================
    // ENREGISTREMENT
    // ==========================================

    private Avis enregistrer(Avis avis) {

        try {

            return avisRepository.saveAndFlush(avis);

        } catch (DataIntegrityViolationException e) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Conflit lors de l'enregistrement de l'avis.",
                    e
            );
        }
    }

    // ==========================================
    // VALIDATION DE LA NOTE
    // ==========================================

    private void validerNote(Integer note) {

        if (note == null || note < 1 || note > 5) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La note doit être comprise entre 1 et 5."
            );
        }
    }

    // ==========================================
    // VALIDATION DU COMMENTAIRE
    // ==========================================

    private void validerCommentaire(String commentaire) {

        if (commentaire == null || commentaire.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le commentaire est obligatoire."
            );
        }

        if (commentaire.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le commentaire ne doit pas dépasser 255 caractères."
            );
        }
    }

    // ==========================================
    // VALIDATION DE L'AUTEUR
    // ==========================================

    private void validerAuteur(String auteurId) {

        if (auteurId == null || auteurId.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'identifiant de l'auteur est obligatoire."
            );
        }

        if (auteurId.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'identifiant de l'auteur ne doit pas dépasser 255 caractères."
            );
        }
    }

    // ==========================================
    // CONVERSION MANUELLE DTO
    // ==========================================

    private AvisDto versDto(Avis avis) {

        return new AvisDto(
                avis.getId(),
                avis.getNote(),
                avis.getCommentaire(),
                avis.getAuteurId(),
                avis.getDateCreation()
        );
    }

    public record AvisDto(
            Long id,
            Integer note,
            String commentaire,
            String auteurId,
            LocalDateTime dateCreation
    ) {}
}