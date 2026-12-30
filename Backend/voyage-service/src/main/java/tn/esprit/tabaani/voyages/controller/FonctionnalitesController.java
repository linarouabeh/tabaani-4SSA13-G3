package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.*;
import tn.esprit.tabaani.voyages.service.*;

@RestController
@RequestMapping("/api/trips")
@Tag(name = "Fonctionnalites avancees", description = "OpenFeign (synchrone) et RabbitMQ (asynchrone)")
public class FonctionnalitesController {

    private final ItineraireService itineraireService;
    private final SurpriseService surpriseService;
    private final BudgetService budgetService;
    private final KitService kitService;
    private final SagaAnnulationService sagaService;

    public FonctionnalitesController(ItineraireService itineraireService, SurpriseService surpriseService,
                                     BudgetService budgetService, KitService kitService,
                                     SagaAnnulationService sagaService) {
        this.itineraireService = itineraireService;
        this.surpriseService = surpriseService;
        this.budgetService = budgetService;
        this.kitService = kitService;
        this.sagaService = sagaService;
    }

    @Operation(summary = "F1 - Optimiser l'itineraire (Lieux)",
               description = "appliquer=false : simulation ; appliquer=true : enregistre le nouvel ordre")
    @PostMapping("/{id}/itineraire/optimiser")
    public ItineraireResponse optimiser(@PathVariable Long id,
                                        @RequestParam(defaultValue = "false") boolean appliquer) {
        return itineraireService.optimiser(id, appliquer);
    }

    @Operation(summary = "F2 - Generer un voyage surprise (Lieux)")
    @PostMapping("/surprise")
    @ResponseStatus(HttpStatus.CREATED)
    public SurpriseResponse surprise(@RequestBody SurpriseRequest request) {
        return surpriseService.generer(request);
    }

    @Operation(summary = "F3 - Simulateur de budget et prix juste (Location voitures + Marketplace + Lieux)")
    @GetMapping("/{id}/budget")
    public BudgetResponse budget(@PathVariable Long id,
                                 @RequestParam(required = false) Integer participants) {
        return budgetService.simuler(id, participants);
    }

    @Operation(summary = "F4 - Kit de voyage cle en main (Lieux + Marketplace + Location voitures)")
    @GetMapping("/{id}/kit")
    public KitResponse kit(@PathVariable Long id,
                           @RequestParam(required = false) Integer participants) {
        return kitService.construireKit(id, participants);
    }

    @Operation(summary = "F7 - Annuler le voyage avec compensation (saga)")
    @PostMapping("/{id}/annulation-saga")
    public SagaStatutResponse annulationSaga(@PathVariable Long id) {
        return sagaService.lancer(id);
    }

    @Operation(summary = "F7 - Etat de la saga d'annulation")
    @GetMapping("/{id}/annulation-saga")
    public SagaStatutResponse statutSaga(@PathVariable Long id) {
        return sagaService.statut(id);
    }
}
