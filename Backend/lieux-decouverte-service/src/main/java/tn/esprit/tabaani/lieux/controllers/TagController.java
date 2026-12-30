package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.services.TagService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    // CREATE
    @PostMapping
    public ResponseEntity<Tag> ajouterTag(
            @Valid @RequestBody Tag demande) {

        Tag nouveauTag = tagService.ajouterTag(demande);

        return ResponseEntity
                .created(URI.create("/api/tags/" + nouveauTag.getId()))
                .body(nouveauTag);
    }

    // READ ALL
    @GetMapping
    public List<Tag> afficherTags() {
        return tagService.afficherTags();
    }

    // READ BY ID
    @GetMapping("/{id}")
    public Tag afficherTag(@PathVariable("id") Long id) {
        return tagService.afficherTag(id);
    }

    // UPDATE
    @PutMapping("/{id}")
    public Tag modifierTag(
            @PathVariable("id") Long id,
            @Valid @RequestBody Tag demande) {

        return tagService.modifierTag(id, demande);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerTag(
            @PathVariable("id") Long id) {

        tagService.supprimerTag(id);

        return ResponseEntity.noContent().build();
    }
}