package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.services.FermetureLieuService;

import tn.esprit.tabaani.lieux.services.FermetureLieuService.Demande;
import tn.esprit.tabaani.lieux.services.FermetureLieuService.Resultat;
import tn.esprit.tabaani.lieux.services.FermetureLieuService.Disponibilite;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/lieux")
public class FermetureLieuController {

    private final FermetureLieuService fermetureLieuService;

    public FermetureLieuController(
            FermetureLieuService fermetureLieuService
    ) {
        this.fermetureLieuService = fermetureLieuService;
    }

    // ==========================================
    // Ajouter une fermeture temporaire
    // ==========================================

    @PostMapping("/{lieuId}/fermetures")
    public ResponseEntity<Resultat> ajouterFermeture(

            @PathVariable("lieuId")
            Long lieuId,

            @Valid
            @RequestBody
            Demande demande

    ) {

        Resultat resultat =
                fermetureLieuService.ajouterFermeture(
                        lieuId,
                        demande
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(resultat);
    }

    // ==========================================
    // Afficher les fermetures d'un lieu
    // ==========================================

    @GetMapping("/{lieuId}/fermetures")
    public ResponseEntity<List<Resultat>> afficherFermetures(

            @PathVariable("lieuId")
            Long lieuId

    ) {

        return ResponseEntity.ok(
                fermetureLieuService.afficherFermetures(
                        lieuId
                )
        );
    }

    // ==========================================
    // Vérifier la disponibilité d'un lieu
    // ==========================================

    @GetMapping("/{lieuId}/disponibilite")
    public ResponseEntity<Disponibilite> verifierDisponibilite(

            @PathVariable("lieuId")
            Long lieuId,

            @RequestParam("debut")
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE_TIME
            )
            LocalDateTime debut,

            @RequestParam("fin")
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE_TIME
            )
            LocalDateTime fin

    ) {

        return ResponseEntity.ok(
                fermetureLieuService.verifierDisponibilite(
                        lieuId,
                        debut,
                        fin
                )
        );
    }

    // ==========================================
    // Supprimer une fermeture
    // ==========================================

    @DeleteMapping("/{lieuId}/fermetures/{fermetureId}")
    public ResponseEntity<Void> supprimerFermeture(

            @PathVariable("lieuId")
            Long lieuId,

            @PathVariable("fermetureId")
            Long fermetureId

    ) {

        fermetureLieuService.supprimerFermeture(
                lieuId,
                fermetureId
        );

        return ResponseEntity.noContent().build();
    }
}