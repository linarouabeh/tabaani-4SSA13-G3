
package tn.esprit.tabaani.lieux.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.OffreCovoiturageResponse;
import tn.esprit.tabaani.lieux.dto.RecommandationCovoiturageResponse;
import tn.esprit.tabaani.lieux.services.OffreCovoiturageService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/offres-covoiturage")
@Tag(
        name = "A1 - Offres de covoiturage",
        description = "Recommandations basees sur les "
                + "evenements RabbitMQ recus de Covoiturage"
)
public class OffreCovoiturageController {

    private final OffreCovoiturageService offreService;

    public OffreCovoiturageController(
            OffreCovoiturageService offreService
    ) {
        this.offreService = offreService;
    }

    @GetMapping("/recommandations")
    @Operation(
            summary = "Rechercher les offres compatibles",
            description = "Filtrer les offres locales selon "
                    + "les villes, les horaires, les places "
                    + "disponibles et le budget total."
    )
    public RecommandationCovoiturageResponse recommander(

            @RequestParam String depart,

            @RequestParam String destination,

            @RequestParam Integer nombrePersonnes,

            @RequestParam
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE_TIME
            )
            LocalDateTime departMin,

            @RequestParam
            @DateTimeFormat(
                    iso = DateTimeFormat.ISO.DATE_TIME
            )
            LocalDateTime arriveeMax,

            @RequestParam BigDecimal budget

    ) {

        try {

            List<OffreCovoiturageResponse> offres =
                    offreService.rechercherOffres(
                                    depart,
                                    destination,
                                    nombrePersonnes,
                                    departMin,
                                    arriveeMax,
                                    budget
                            )
                            .stream()
                            .map(offre ->
                                    OffreCovoiturageResponse.depuis(
                                            offre,
                                            nombrePersonnes
                                    )
                            )
                            .toList();

            boolean solutionTrouvee = !offres.isEmpty();

            OffreCovoiturageResponse meilleureOffre =
                    solutionTrouvee
                            ? offres.get(0)
                            : null;

            String message = solutionTrouvee
                    ? "Offres compatibles trouvees "
                    + "dans les donnees locales."
                    : "Aucune offre compatible "
                    + "dans les donnees locales.";

            return new RecommandationCovoiturageResponse(

                    depart.trim(),
                    destination.trim(),
                    nombrePersonnes,
                    departMin,
                    arriveeMax,
                    budget,
                    solutionTrouvee,
                    offres.size(),
                    meilleureOffre,
                    offres,
                    "RABBITMQ_A1_POSTGRESQL",
                    message
            );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );
        }
    }

    @GetMapping("/{trajetId}")
    @Operation(
            summary = "Consulter une offre locale",
            description = "Consulter le dernier etat connu "
                    + "du trajet, y compris les offres "
                    + "annulees ou supprimees."
    )
    public OffreCovoiturageResponse consulter(

            @PathVariable Long trajetId

    ) {

        try {

            return offreService.consulterOffre(trajetId)

                    .map(offre ->
                            OffreCovoiturageResponse.depuis(
                                    offre,
                                    null
                            )
                    )

                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Offre de covoiturage introuvable."
                            )
                    );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage(),
                    exception
            );
        }
    }
}
