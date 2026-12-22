package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.lieux.services.CompatibiliteItineraireService;
import tn.esprit.tabaani.lieux.services.CompatibiliteItineraireService.Demande;
import tn.esprit.tabaani.lieux.services.CompatibiliteItineraireService.Resultat;

@RestController
@RequestMapping("/api/lieux")
public class CompatibiliteItineraireController {

    private final CompatibiliteItineraireService service;

    public CompatibiliteItineraireController(CompatibiliteItineraireService service) {
        this.service = service;
    }

    @PostMapping("/{id}/compatibilite-itineraire")
    public Resultat verifier(
            @PathVariable("id") Long id,
            @Valid @RequestBody Demande demande
    ) {
        return service.verifier(id, demande);
    }
}