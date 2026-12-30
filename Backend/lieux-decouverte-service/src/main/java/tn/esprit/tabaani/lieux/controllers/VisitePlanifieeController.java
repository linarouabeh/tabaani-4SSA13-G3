
package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.dto.VisitePlanifieeRequest;
import tn.esprit.tabaani.lieux.dto.VisitePlanifieeResponse;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;

@RestController
@RequestMapping("/api/visites-planifiees")
public class VisitePlanifieeController {

    private final VisitePlanifieeService visiteService;

    public VisitePlanifieeController(
            VisitePlanifieeService visiteService
    ) {
        this.visiteService = visiteService;
    }

    @PostMapping
    public ResponseEntity<VisitePlanifieeResponse> confirmer(
            @Valid @RequestBody VisitePlanifieeRequest request
    ) {

        VisitePlanifieeResponse response =
                visiteService.enregistrerVisite(
                        request.lieuId(),
                        request.voyageId(),
                        request.etapeId(),
                        request.dateDebut(),
                        request.dateFin(),
                        request.trajetIds()
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<VisitePlanifieeResponse> consulter(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                visiteService.consulterVisite(id)
        );
    }
}
