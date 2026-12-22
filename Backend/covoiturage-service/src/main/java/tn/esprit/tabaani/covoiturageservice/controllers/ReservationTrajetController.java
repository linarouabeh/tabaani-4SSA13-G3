package tn.esprit.tabaani.covoiturageservice.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.covoiturageservice.entities.ReservationTrajet;
import tn.esprit.tabaani.covoiturageservice.services.ReservationTrajetService;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationTrajetController {

    private final ReservationTrajetService reservationService;

    public ReservationTrajetController(ReservationTrajetService reservationService) {
        this.reservationService = reservationService;
    }

    // CREATE - Ajouter une réservation
    @PostMapping
    public ResponseEntity<ReservationTrajet> ajouter(
            @RequestBody ReservationTrajet reservation) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.ajouter(reservation));
    }

    // READ - Afficher toutes les réservations
    @GetMapping
    public List<ReservationTrajet> lister() {
        return reservationService.lister();
    }

    // READ - Rechercher par ID
    @GetMapping("/{id}")
    public ReservationTrajet trouverParId(@PathVariable Long id) {
        return reservationService.trouverParId(id);
    }

    // UPDATE - Modifier une réservation (ex. confirmer / annuler via le statut)
    @PutMapping("/{id}")
    public ReservationTrajet modifier(
            @PathVariable Long id,
            @RequestBody ReservationTrajet reservation) {

        return reservationService.modifier(id, reservation);
    }

    // DELETE - Supprimer une réservation
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        reservationService.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
