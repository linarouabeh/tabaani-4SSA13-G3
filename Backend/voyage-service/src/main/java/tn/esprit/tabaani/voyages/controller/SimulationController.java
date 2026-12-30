package tn.esprit.tabaani.voyages.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import tn.esprit.tabaani.voyages.config.RabbitMQConfig;
import tn.esprit.tabaani.voyages.messaging.EvenementPublisher;
import tn.esprit.tabaani.voyages.messaging.Evenements;

/**
 * Simule les messages que le microservice Paiements enverra.
 * Le message passe vraiment par RabbitMQ (exchange tabaani.events) puis revient dans le listener.
 * A retirer quand Paiements sera branche.
 */
@RestController
@RequestMapping("/api/simulation")
@Tag(name = "Simulation Paiements", description = "Publie les evenements de Paiements sur RabbitMQ pour tester")
public class SimulationController {

    private final EvenementPublisher publisher;

    public SimulationController(EvenementPublisher publisher) {
        this.publisher = publisher;
    }

    @Operation(summary = "F5 - Simuler paiement.expire (pas de paiement sous 24 h)")
    @PostMapping("/paiement-expire")
    public String paiementExpire(@RequestParam Long voyageId, @RequestParam Long participationId) {
        publisher.publier(RabbitMQConfig.RK_PAIEMENT_EXPIRE, new Evenements.PaiementExpire(voyageId, participationId));
        return "paiement.expire publie sur " + RabbitMQConfig.EXCHANGE;
    }

    @Operation(summary = "F7 - Simuler remboursement.effectue")
    @PostMapping("/remboursement-effectue")
    public String remboursementEffectue(@RequestParam Long voyageId, @RequestParam Long participationId) {
        publisher.publier(RabbitMQConfig.RK_REMBOURSEMENT_EFFECTUE, new Evenements.RemboursementEffectue(voyageId, participationId));
        return "remboursement.effectue publie sur " + RabbitMQConfig.EXCHANGE;
    }
}
