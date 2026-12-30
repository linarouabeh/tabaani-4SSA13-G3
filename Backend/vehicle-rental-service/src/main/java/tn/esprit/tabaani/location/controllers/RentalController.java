package tn.esprit.tabaani.location.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tn.esprit.tabaani.location.dto.*;
import tn.esprit.tabaani.location.services.RentalService;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/locations")
@Tag(name = "Locations", description = "Réservations, dossiers, prise en charge et états des lieux")
public class RentalController {

    private final RentalService service;

    public RentalController(RentalService service) { this.service = service; }

    @PostMapping
    @Operation(summary = "Demander une réservation (→ 202 ; caution asynchrone si activée)")
    public ResponseEntity<ReservationResponse> create(@Valid @RequestBody ReservationRequest r) {
        ReservationResponse created = service.create(r);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.accepted().location(location).body(created);
    }

    @GetMapping
    @Operation(summary = "Lister les réservations (filtre customerId optionnel)")
    public List<ReservationResponse> list(@RequestParam(required = false) Long customerId) {
        return service.list(customerId);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une réservation")
    public ReservationResponse get(@PathVariable Long id) { return service.get(id); }

    @GetMapping("/{id}/dossier")
    @Operation(summary = "Dossier location : réservation + éligibilité")
    public DossierResponse dossier(@PathVariable Long id) { return service.dossier(id); }

    @PostMapping("/{id}/prise-en-charge")
    @Operation(summary = "Prise en charge : CHECK_IN d’une réservation confirmée")
    public ResponseEntity<InspectionResponse> handover(@PathVariable Long id, @Valid @RequestBody HandoverRequest r) {
        return ResponseEntity.status(201).body(service.handover(id, r));
    }

    @PatchMapping("/{id}/confirmation")
    @Operation(summary = "Confirmer une réservation (caution reçue)")
    public ReservationResponse confirm(@PathVariable Long id) { return service.confirm(id); }

    @PatchMapping("/{id}/annulation")
    @Operation(summary = "Annuler ; si CONFIRMEE → async deposit.refund.requested")
    public ReservationResponse cancel(@PathVariable Long id) { return service.cancel(id); }

    @PostMapping("/{id}/inspections")
    @Operation(summary = "État des lieux CHECK_IN / CHECK_OUT (CHECK_OUT → async rental.completed)")
    public ResponseEntity<InspectionResponse> inspect(@PathVariable Long id, @Valid @RequestBody InspectionRequest r) {
        return ResponseEntity.status(201).body(service.inspect(id, r));
    }
}
