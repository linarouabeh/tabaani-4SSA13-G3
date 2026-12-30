package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.lieux.dto.OptimisationTransportRequest;
import tn.esprit.tabaani.lieux.dto.OptimisationTransportResponse;
import tn.esprit.tabaani.lieux.services.OptimisationTransportService;

@RestController
@RequestMapping("/api/lieux")
public class OptimisationTransportController {

    private final OptimisationTransportService
            optimisationTransportService;

    public OptimisationTransportController(
            OptimisationTransportService optimisationTransportService
    ) {
        this.optimisationTransportService =
                optimisationTransportService;
    }

    @PostMapping("/{lieuId}/optimisation-transport")
    public ResponseEntity<OptimisationTransportResponse>
    optimiserTransport(

            @PathVariable("lieuId") Long lieuId,

            @Valid @RequestBody
            OptimisationTransportRequest demande
    ) {

        OptimisationTransportResponse resultat =
                optimisationTransportService.optimiserTransport(
                        lieuId,
                        demande
                );

        return ResponseEntity.ok(resultat);
    }
}