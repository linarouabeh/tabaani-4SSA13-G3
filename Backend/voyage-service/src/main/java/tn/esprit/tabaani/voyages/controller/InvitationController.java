package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.entity.Invitation;
import tn.esprit.tabaani.voyages.service.InvitationService;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{voyageId}/invitations")
@Tag(name = "Invitations", description = "Invitations a rejoindre un voyage")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @Operation(summary = "Lister les invitations d'un voyage")
    @GetMapping
    public List<Invitation> getAll(@PathVariable("voyageId") Long voyageId) {
        return invitationService.findByVoyage(voyageId);
    }

    @Operation(summary = "Consulter une invitation")
    @GetMapping("/{id}")
    public Invitation getById(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return invitationService.findById(voyageId, id);
    }

    @Operation(summary = "Envoyer une invitation")
    @PostMapping
    public ResponseEntity<Invitation> envoyer(@PathVariable("voyageId") Long voyageId,
                                              @RequestBody Invitation invitation) {
        return ResponseEntity.status(HttpStatus.CREATED).body(invitationService.envoyer(voyageId, invitation));
    }

    @Operation(summary = "Accepter une invitation")
    @PatchMapping("/{id}/accepter")
    public Invitation accepter(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return invitationService.accepter(voyageId, id);
    }

    @Operation(summary = "Refuser une invitation")
    @PatchMapping("/{id}/refuser")
    public Invitation refuser(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        return invitationService.refuser(voyageId, id);
    }

    @Operation(summary = "Supprimer une invitation")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("voyageId") Long voyageId, @PathVariable("id") Long id) {
        invitationService.delete(voyageId, id);
        return ResponseEntity.noContent().build();
    }
}
