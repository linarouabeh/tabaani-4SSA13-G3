package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.entity.Etape;
import tn.esprit.tabaani.voyages.service.EtapeService;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{voyageId}/etapes")
@Tag(name = "Etapes", description = "Itineraire d'un voyage")
public class EtapeController {

    private final EtapeService etapeService;

    public EtapeController(EtapeService etapeService) {
        this.etapeService = etapeService;
    }

    @Operation(summary = "Lister les etapes d'un voyage (dans l'ordre)")
    @GetMapping
    public List<Etape> getAll(@PathVariable("voyageId") Long voyageId) {
        return etapeService.findByVoyage(voyageId);
    }

    @Operation(summary = "Consulter une etape")
    @GetMapping("/{etapeId}")
    public Etape getById(@PathVariable("voyageId") Long voyageId, @PathVariable("etapeId") Long etapeId) {
        return etapeService.findById(voyageId, etapeId);
    }

    @Operation(summary = "Ajouter une etape")
    @PostMapping
    public ResponseEntity<Etape> create(@PathVariable("voyageId") Long voyageId, @RequestBody Etape etape) {
        return ResponseEntity.status(HttpStatus.CREATED).body(etapeService.create(voyageId, etape));
    }

    @Operation(summary = "Modifier une etape")
    @PutMapping("/{etapeId}")
    public Etape update(@PathVariable("voyageId") Long voyageId, @PathVariable("etapeId") Long etapeId,
                        @RequestBody Etape etape) {
        return etapeService.update(voyageId, etapeId, etape);
    }

    @Operation(summary = "Supprimer une etape")
    @DeleteMapping("/{etapeId}")
    public ResponseEntity<Void> delete(@PathVariable("voyageId") Long voyageId, @PathVariable("etapeId") Long etapeId) {
        etapeService.delete(voyageId, etapeId);
        return ResponseEntity.noContent().build();
    }
}
