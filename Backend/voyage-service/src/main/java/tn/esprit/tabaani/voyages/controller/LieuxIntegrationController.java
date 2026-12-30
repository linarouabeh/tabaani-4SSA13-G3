package tn.esprit.tabaani.voyages.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.client.LieuxClient;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;

import java.util.List;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class LieuxIntegrationController {

    private final LieuxClient lieuxClient;

    /** Lieux disponibles, recuperes via OpenFeign depuis le microservice Lieux. */
    @GetMapping("/lieux-disponibles")
    public List<LieuDto> lieuxDisponibles() {
        return lieuxClient.getAll();
    }
}