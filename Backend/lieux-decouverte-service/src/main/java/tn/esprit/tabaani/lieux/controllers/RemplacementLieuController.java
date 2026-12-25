package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.tabaani.lieux.dto.RemplacementLieuRequest;
import tn.esprit.tabaani.lieux.dto.RemplacementLieuResponse;
import tn.esprit.tabaani.lieux.services.RemplacementLieuService;

@RestController
@RequestMapping("/api/lieux")
public class RemplacementLieuController {

    private final RemplacementLieuService service;

    public RemplacementLieuController(
            RemplacementLieuService service
    ) {
        this.service = service;
    }

    // ==========================================
    // F4 - Remplacement intelligent d'un lieu
    // ==========================================

    @PostMapping("/{lieuId}/remplacement")

    public RemplacementLieuResponse rechercherRemplacement(

            @PathVariable("lieuId")
            Long lieuId,

            @Valid
            @RequestBody
            RemplacementLieuRequest demande

    ) {

        return service.rechercherRemplacement(
                lieuId,
                demande
        );
    }
}