package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.repositories.CategorieRepository;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategorieController {

    private final CategorieRepository categorieRepository;

    public CategorieController(CategorieRepository categorieRepository) {
        this.categorieRepository = categorieRepository;
    }

    @PostMapping
    public ResponseEntity<Categorie> ajouterCategorie(
            @Valid @RequestBody Categorie categorie) {

        categorie.setId(null);
        Categorie nouvelleCategorie = categorieRepository.save(categorie);

        return ResponseEntity
                .created(URI.create("/api/categories/" + nouvelleCategorie.getId()))
                .body(nouvelleCategorie);
    }

    @GetMapping
    public List<Categorie> afficherCategories() {
        return categorieRepository.findAll();
    }

    @GetMapping("/{id}")
    public Categorie afficherCategorie(@PathVariable("id") Long id) {
        return trouverCategorie(id);
    }

    @PutMapping("/{id}")
    public Categorie modifierCategorie(
            @PathVariable("id") Long id,
            @Valid @RequestBody Categorie demande) {

        Categorie categorie = trouverCategorie(id);
        categorie.setNom(demande.getNom());
        categorie.setDescription(demande.getDescription());

        return categorieRepository.save(categorie);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerCategorie(@PathVariable("id") Long id) {
        Categorie categorie = trouverCategorie(id);

        try {
            categorieRepository.delete(categorie);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette catégorie est encore utilisée par un lieu.",
                    e
            );
        }

        return ResponseEntity.noContent().build();
    }

    private Categorie trouverCategorie(Long id) {
        return categorieRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Catégorie introuvable."
                ));
    }
}