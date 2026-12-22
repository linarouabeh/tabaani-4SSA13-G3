package tn.esprit.tabaani.covoiturageservice.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.services.TrajetService;

import java.util.List;

@RestController
@RequestMapping("/api/trajets")
public class TrajetController {

    private final TrajetService trajetService;

    public TrajetController(TrajetService trajetService) {
        this.trajetService = trajetService;
    }

    // CREATE - Ajouter un trajet
    @PostMapping
    public ResponseEntity<Trajet> ajouter(
            @RequestBody Trajet trajet) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(trajetService.ajouter(trajet));
    }

    // READ - Afficher tous les trajets
    @GetMapping
    public List<Trajet> lister() {
        return trajetService.lister();
    }

    // READ - Rechercher par ID
    @GetMapping("/{id}")
    public Trajet trouverParId(@PathVariable Long id) {
        return trajetService.trouverParId(id);
    }

    // UPDATE - Modifier un trajet
    @PutMapping("/{id}")
    public Trajet modifier(
            @PathVariable Long id,
            @RequestBody Trajet trajet) {

        return trajetService.modifier(id, trajet);
    }

    // DELETE - Supprimer un trajet
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        trajetService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
