package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.service.VoyageService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trips")
@Tag(name = "Voyages", description = "CRUD des voyages et sorties pedagogiques")
public class VoyageController {

    private final VoyageService voyageService;

    @Value("${server.port}")
    private String port;

    public VoyageController(VoyageService voyageService) {
        this.voyageService = voyageService;
    }

    @Operation(summary = "Lister les voyages")
    @GetMapping
    public List<Voyage> getAll() {
        return voyageService.findAll();
    }

    @Operation(summary = "Consulter un voyage")
    @GetMapping("/{id}")
    public Voyage getById(@PathVariable("id") Long id) {
        return voyageService.findById(id);
    }

    @Operation(summary = "Creer un voyage (statut BROUILLON)")
    @PostMapping
    public ResponseEntity<Voyage> create(@RequestBody Voyage voyage) {
        return ResponseEntity.status(HttpStatus.CREATED).body(voyageService.create(voyage));
    }

    @Operation(summary = "Modifier un voyage")
    @PutMapping("/{id}")
    public Voyage update(@PathVariable("id") Long id, @RequestBody Voyage voyage) {
        return voyageService.update(id, voyage);
    }

    @Operation(summary = "Supprimer un voyage")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        voyageService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Publier un voyage")
    @PatchMapping("/{id}/publier")
    public Voyage publier(@PathVariable("id") Long id) {
        return voyageService.publier(id);
    }

    @Operation(summary = "Annuler un voyage")
    @PatchMapping("/{id}/annuler")
    public Voyage annuler(@PathVariable("id") Long id) {
        return voyageService.annuler(id);
    }

    @Operation(summary = "Instance qui repond (test du load balancing via la Gateway)")
    @GetMapping("/instance")
    public Map<String, String> instance() {
        return Map.of("service", "voyages", "port", port);
    }
}
