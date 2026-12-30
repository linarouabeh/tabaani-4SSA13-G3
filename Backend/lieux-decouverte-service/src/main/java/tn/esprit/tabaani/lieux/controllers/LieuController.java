package tn.esprit.tabaani.lieux.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.services.ILieuService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/lieux")
@Tag(
        name = "Lieux",
        description = "Gestion des lieux touristiques"
)
public class LieuController {

    private final ILieuService lieuService;

    public LieuController(ILieuService lieuService) {
        this.lieuService = lieuService;
    }

    // ================= AJOUT =================

    @Operation(summary = "Ajouter un lieu")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Lieu créé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Lieu.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Données invalides",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "JWT absent ou invalide",
                    content = @Content),
            @ApiResponse(responseCode = "403",
                    description = "Accès interdit",
                    content = @Content),
            @ApiResponse(
                    responseCode = "404",
                    description = "Catégorie ou tag introuvable",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            )
    })
    @PostMapping
    public ResponseEntity<Lieu> ajouterLieu(
            @Valid @RequestBody Lieu lieu) {

        Lieu nouveauLieu = lieuService.ajouterLieu(lieu);

        URI emplacement = URI.create(
                "/api/lieux/" + nouveauLieu.getId()
        );

        return ResponseEntity
                .created(emplacement)
                .body(nouveauLieu);
    }

    // ================= LISTE =================

    @Operation(summary = "Afficher tous les lieux")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Liste des lieux",
                    content = @Content(
                            mediaType = "application/json",
                            array = @ArraySchema(
                                    schema = @Schema(implementation = Lieu.class)
                            )
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "JWT absent ou invalide",
                    content = @Content),
            @ApiResponse(responseCode = "403",
                    description = "Accès interdit",
                    content = @Content)
    })
    @GetMapping
    public List<Lieu> afficherLieux() {
        return lieuService.afficherLieux();
    }

    // ================= RECHERCHE =================

    @Operation(summary = "Afficher un lieu par son identifiant")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Lieu trouvé",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Lieu.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Identifiant invalide",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "JWT absent ou invalide",
                    content = @Content),
            @ApiResponse(responseCode = "403",
                    description = "Accès interdit",
                    content = @Content),
            @ApiResponse(
                    responseCode = "404",
                    description = "Lieu introuvable",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            )
    })
    @GetMapping("/{id}")
    public Lieu afficherLieuParId(@PathVariable("id") Long id) {
        return lieuService.afficherLieuParId(id);
    }

    // ================= MODIFICATION =================

    @Operation(summary = "Modifier un lieu")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Lieu modifié",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = Lieu.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Données invalides",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "JWT absent ou invalide",
                    content = @Content),
            @ApiResponse(responseCode = "403",
                    description = "Accès interdit",
                    content = @Content),
            @ApiResponse(
                    responseCode = "404",
                    description = "Lieu, catégorie ou tag introuvable",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            )
    })
    @PutMapping("/{id}")
    public Lieu modifierLieu(
            @PathVariable("id") Long id,
            @Valid @RequestBody Lieu lieu) {

        return lieuService.modifierLieu(id, lieu);
    }

    // ================= SUPPRESSION =================

    @Operation(
            summary = "Supprimer un lieu",
            description = "Action réservée aux administrateurs"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204",
                    description = "Lieu supprimé",
                    content = @Content),
            @ApiResponse(
                    responseCode = "400",
                    description = "Identifiant invalide",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            ),
            @ApiResponse(responseCode = "401",
                    description = "JWT absent ou invalide",
                    content = @Content),
            @ApiResponse(responseCode = "403",
                    description = "Rôle ADMIN obligatoire",
                    content = @Content),
            @ApiResponse(
                    responseCode = "404",
                    description = "Lieu introuvable",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Des données associées empêchent la suppression",
                    content = @Content(
                            mediaType = "application/problem+json",
                            schema = @Schema(implementation = ProblemDetail.class)
                    )
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerLieu(
            @PathVariable("id") Long id) {

        lieuService.supprimerLieu(id);

        return ResponseEntity.noContent().build();
    }
}