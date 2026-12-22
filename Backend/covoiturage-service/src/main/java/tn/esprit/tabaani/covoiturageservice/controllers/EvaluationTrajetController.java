package tn.esprit.tabaani.covoiturageservice.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.covoiturageservice.entities.EvaluationTrajet;
import tn.esprit.tabaani.covoiturageservice.services.EvaluationTrajetService;

import java.util.List;

@RestController
@RequestMapping("/api/evaluations")
public class EvaluationTrajetController {

    private final EvaluationTrajetService evaluationService;

    public EvaluationTrajetController(EvaluationTrajetService evaluationService) {
        this.evaluationService = evaluationService;
    }

    // CREATE - Ajouter une évaluation
    @PostMapping
    public ResponseEntity<EvaluationTrajet> ajouter(
            @RequestBody EvaluationTrajet evaluation) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(evaluationService.ajouter(evaluation));
    }

    // READ - Afficher toutes les évaluations
    @GetMapping
    public List<EvaluationTrajet> lister() {
        return evaluationService.lister();
    }

    // READ - Rechercher par ID
    @GetMapping("/{id}")
    public EvaluationTrajet trouverParId(@PathVariable Long id) {
        return evaluationService.trouverParId(id);
    }

    // UPDATE - Modifier une évaluation (note et commentaire)
    @PutMapping("/{id}")
    public EvaluationTrajet modifier(
            @PathVariable Long id,
            @RequestBody EvaluationTrajet evaluation) {

        return evaluationService.modifier(id, evaluation);
    }

    // DELETE - Supprimer une évaluation
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        evaluationService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
