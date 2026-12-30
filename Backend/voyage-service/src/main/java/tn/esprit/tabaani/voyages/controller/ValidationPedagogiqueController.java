package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.dto.DecisionRequest;
import tn.esprit.tabaani.voyages.entity.ValidationPedagogique;
import tn.esprit.tabaani.voyages.service.ValidationPedagogiqueService;

@RestController
@RequestMapping("/api/trips/{voyageId}/validation")
@Tag(name = "Validation pedagogique", description = "Validation d'une sortie par un enseignant")
public class ValidationPedagogiqueController {

    private final ValidationPedagogiqueService validationService;

    public ValidationPedagogiqueController(ValidationPedagogiqueService validationService) {
        this.validationService = validationService;
    }

    @Operation(summary = "Consulter la validation d'une sortie")
    @GetMapping
    public ValidationPedagogique get(@PathVariable("voyageId") Long voyageId) {
        return validationService.findByVoyage(voyageId);
    }

    @Operation(summary = "Demander la validation (sortie pedagogique uniquement)")
    @PostMapping
    public ResponseEntity<ValidationPedagogique> demander(@PathVariable("voyageId") Long voyageId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(validationService.demander(voyageId));
    }

    @Operation(summary = "Valider la sortie (enseignant)")
    @PatchMapping("/valider")
    public ValidationPedagogique valider(@PathVariable("voyageId") Long voyageId,
                                         @RequestBody DecisionRequest decision) {
        return validationService.valider(voyageId, decision);
    }

    @Operation(summary = "Refuser la sortie (enseignant)")
    @PatchMapping("/refuser")
    public ValidationPedagogique refuser(@PathVariable("voyageId") Long voyageId,
                                         @RequestBody DecisionRequest decision) {
        return validationService.refuser(voyageId, decision);
    }

    @Operation(summary = "Supprimer la validation")
    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable("voyageId") Long voyageId) {
        validationService.delete(voyageId);
        return ResponseEntity.noContent().build();
    }
}
