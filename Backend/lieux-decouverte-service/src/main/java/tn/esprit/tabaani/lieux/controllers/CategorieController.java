package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.services.ICategorieService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategorieController {

    private final ICategorieService categorieService;

    public CategorieController(
            ICategorieService categorieService
    ) {
        this.categorieService = categorieService;
    }

    // CREATE
    @PostMapping
    public ResponseEntity<Categorie> ajouterCategorie(
            @Valid @RequestBody Categorie categorie
    ) {

        Categorie nouvelleCategorie =
                categorieService.ajouterCategorie(categorie);

        return ResponseEntity
                .created(URI.create(
                        "/api/categories/" + nouvelleCategorie.getId()
                ))
                .body(nouvelleCategorie);
    }

    // READ ALL
    @GetMapping
    public List<Categorie> afficherCategories() {

        return categorieService.afficherCategories();
    }

    // READ BY ID
    @GetMapping("/{id}")
    public Categorie afficherCategorie(
            @PathVariable("id") Long id
    ) {

        return categorieService.afficherCategorie(id);
    }

    // UPDATE
    @PutMapping("/{id}")
    public Categorie modifierCategorie(
            @PathVariable("id") Long id,
            @Valid @RequestBody Categorie demande
    ) {

        return categorieService.modifierCategorie(id, demande);
    }

    // DELETE
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerCategorie(
            @PathVariable("id") Long id
    ) {

        categorieService.supprimerCategorie(id);

        return ResponseEntity.noContent().build();
    }
}