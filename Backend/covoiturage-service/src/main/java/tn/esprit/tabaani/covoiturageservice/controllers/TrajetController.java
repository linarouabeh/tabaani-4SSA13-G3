package tn.esprit.tabaani.covoiturageservice.controllers;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import tn.esprit.tabaani.covoiturageservice.dto.PointRendezVousDto;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.services.PointRendezVousService;
import tn.esprit.tabaani.covoiturageservice.services.TrajetService;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/trajets")
public class TrajetController {

    private final TrajetService trajetService;
    private final PointRendezVousService pointRendezVousService;

    public TrajetController(TrajetService trajetService,
                             PointRendezVousService pointRendezVousService) {
        this.trajetService = trajetService;
        this.pointRendezVousService = pointRendezVousService;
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

    // READ - Recherche de trajets disponibles pour un creneau (F3, consommee par Lieux & Decouverte)
    @GetMapping("/disponibles")
    public List<TrajetDisponibleDto> disponibles(
            @RequestParam String depart,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime departMin,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime arriveeMax) {
        return trajetService.rechercherDisponibles(depart, destination, departMin, arriveeMax);
    }

    // F1 - Recommandation des points de rendez-vous autour d'une position
    @Operation(
            summary = "Recommander les points de rendez-vous d'un trajet",
            description = "Recupere dynamiquement les lieux du microservice Lieux & Decouverte "
                    + "et retourne ceux qui conviennent a un rassemblement (parking, place publique, "
                    + "station-service) situes dans le rayon demande autour de la position, tries par "
                    + "distance croissante. Le premier resultat porte recommande = true ; la liste est "
                    + "vide si aucun lieu ne correspond.",
            tags = {"F1 - Points de rendez-vous"})
    @GetMapping("/{id}/points-rendez-vous")
    public List<PointRendezVousDto> pointsRendezVous(
            @PathVariable Long id,
            @Parameter(description = "Latitude de la position de reference", example = "36.86000")
            @RequestParam double latitude,
            @Parameter(description = "Longitude de la position de reference", example = "10.19500")
            @RequestParam double longitude,
            @Parameter(description = "Rayon de recherche en kilometres (strictement positif)", example = "2")
            @RequestParam(defaultValue = "2") double rayonKm) {
        return pointRendezVousService.recommander(id, latitude, longitude, rayonKm);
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
