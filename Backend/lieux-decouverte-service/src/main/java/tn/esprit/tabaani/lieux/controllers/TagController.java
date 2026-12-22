package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.repositories.TagRepository;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagRepository tagRepository;

    public TagController(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    @PostMapping
    public ResponseEntity<Tag> ajouterTag(@Valid @RequestBody Tag demande) {
        Tag tag = new Tag();
        tag.setNom(demande.getNom().trim());

        Tag nouveauTag = enregistrer(tag);
        return ResponseEntity
                .created(URI.create("/api/tags/" + nouveauTag.getId()))
                .body(nouveauTag);
    }

    @GetMapping
    public List<Tag> afficherTags() {
        return tagRepository.findAll();
    }

    @GetMapping("/{id}")
    public Tag afficherTag(@PathVariable("id") Long id) {
        return trouverTag(id);
    }

    @PutMapping("/{id}")
    public Tag modifierTag(
            @PathVariable("id") Long id,
            @Valid @RequestBody Tag demande) {

        Tag tag = trouverTag(id);
        tag.setNom(demande.getNom().trim());
        return enregistrer(tag);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerTag(@PathVariable("id") Long id) {
        Tag tag = trouverTag(id);

        try {
            tagRepository.delete(tag);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce tag est encore associé à un lieu.", e);
        }

        return ResponseEntity.noContent().build();
    }

    private Tag trouverTag(Long id) {
        return tagRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Tag introuvable."
                ));
    }

    private Tag enregistrer(Tag tag) {
        try {
            return tagRepository.save(tag);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un tag porte déjà ce nom.", e);
        }
    }
}