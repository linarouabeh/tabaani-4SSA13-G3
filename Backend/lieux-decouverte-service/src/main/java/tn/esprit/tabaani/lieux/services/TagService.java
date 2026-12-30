package tn.esprit.tabaani.lieux.services;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.repositories.TagRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.util.List;

@Service
@Transactional
public class TagService {

    private final TagRepository tagRepository;
    private final LieuRepository lieuRepository;

    public TagService(
            TagRepository tagRepository,
            LieuRepository lieuRepository) {

        this.tagRepository = tagRepository;
        this.lieuRepository = lieuRepository;
    }

    // CREATE
    public Tag ajouterTag(Tag demande) {

        String nom = validerNom(demande.getNom());

        if (tagRepository.existsByNom(nom)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Un tag porte déjà ce nom."
            );
        }

        Tag tag = new Tag();
        tag.setNom(nom);

        return enregistrer(tag);
    }

    // READ ALL
    @Transactional(readOnly = true)
    public List<Tag> afficherTags() {
        return tagRepository.findAll();
    }

    // READ BY ID
    @Transactional(readOnly = true)
    public Tag afficherTag(Long id) {

        return tagRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Tag introuvable."
                        ));
    }

    // UPDATE
    public Tag modifierTag(Long id, Tag demande) {

        Tag tag = afficherTag(id);

        String nom = validerNom(demande.getNom());

        if (tagRepository.existsByNomAndIdNot(nom, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Un autre tag porte déjà ce nom."
            );
        }

        tag.setNom(nom);

        return enregistrer(tag);
    }

    // DELETE
    public void supprimerTag(Long id) {

        Tag tag = afficherTag(id);

        if (lieuRepository.existsByTags_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ce tag est encore associé à un lieu."
            );
        }

        try {
            tagRepository.delete(tag);
            tagRepository.flush();

        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ce tag ne peut pas être supprimé.",
                    e
            );
        }
    }

    // Enregistrement avec protection des contraintes SQL
    private Tag enregistrer(Tag tag) {

        try {
            return tagRepository.saveAndFlush(tag);

        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Conflit lors de l'enregistrement du tag.",
                    e
            );
        }
    }

    // Validation et nettoyage du nom
    private String validerNom(String nom) {

        if (nom == null || nom.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le nom du tag est obligatoire."
            );
        }

        return nom.trim();
    }
}