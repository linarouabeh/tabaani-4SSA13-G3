package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.entity.Participation;
import tn.esprit.tabaani.voyages.service.ParticipationService;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{voyageId}/participants")
@Tag(name = "Participations", description = "Inscriptions et controle des places")
public class ParticipationController {

    private final ParticipationService participationService;

    public ParticipationController(ParticipationService participationService) {
        this.participationService = participationService;
    }

    @Operation(summary = "Lister les participants d'un voyage")
    @GetMapping
    public List<Participation> getAll(@PathVariable("voyageId") Long voyageId) {
        return participationService.findByVoyage(voyageId);
    }

    @Operation(summary = "Consulter une participation")
    @GetMapping("/{id}")
    public Participation getById(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return participationService.findById(voyageId, id);
    }

    @Operation(summary = "S'inscrire a un voyage (controle des places)")
    @PostMapping
    public ResponseEntity<Participation> inscrire(@PathVariable("voyageId") Long voyageId,
                                                  @RequestBody Participation participation) {
        return ResponseEntity.status(HttpStatus.CREATED).body(participationService.inscrire(voyageId, participation));
    }

    @Operation(summary = "Confirmer une participation (apres paiement)")
    @PatchMapping("/{id}/confirmer")
    public Participation confirmer(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return participationService.confirmer(voyageId, id);
    }

    @Operation(summary = "Annuler une participation")
    @PatchMapping("/{id}/annuler")
    public Participation annuler(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return participationService.annuler(voyageId, id);
    }

    @Operation(summary = "Supprimer une participation")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        participationService.delete(voyageId, id);
        return ResponseEntity.noContent().build();
    }
}
