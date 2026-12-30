package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.lieux.services.RecommandationMaterielService;
import tn.esprit.tabaani.lieux.services.RecommandationMaterielService.Demande;
import tn.esprit.tabaani.lieux.services.RecommandationMaterielService.Resultat;

@RestController
@RequestMapping("/api/lieux")
public class RecommandationMaterielController {

    private final RecommandationMaterielService service;

    public RecommandationMaterielController(RecommandationMaterielService service) {
        this.service = service;
    }

    @PostMapping("/{id}/recommandation-materiel")
    public Resultat recommander(
            @PathVariable("id") Long id,
            @Valid @RequestBody Demande demande
    ) {
        return service.recommander(id, demande);
    }
}