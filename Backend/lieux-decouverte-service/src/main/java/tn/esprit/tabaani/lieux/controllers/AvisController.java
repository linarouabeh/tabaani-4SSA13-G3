package tn.esprit.tabaani.lieux.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.entities.Avis;
import tn.esprit.tabaani.lieux.repositories.AvisRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/lieux/{lieuId}/avis")
public class AvisController {

    private final AvisRepository avisRepository;
    private final LieuRepository lieuRepository;

    public AvisController(AvisRepository avisRepository, LieuRepository lieuRepository) {
        this.avisRepository = avisRepository;
        this.lieuRepository = lieuRepository;
    }

    @GetMapping
    public List<AvisDto> afficherAvisDuLieu(@PathVariable("lieuId") Long lieuId) {
        if (!lieuRepository.existsById(lieuId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lieu introuvable.");
        }

        return avisRepository.findByLieu_IdOrderByIdAsc(lieuId)
                .stream()
                .map(this::versDto)
                .toList();
    }

    @GetMapping("/{avisId}")
    public AvisDto afficherAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId) {
        return versDto(trouverAvis(lieuId, avisId));
    }

    @PostMapping
    public ResponseEntity<AvisDto> ajouterAvis(
            @PathVariable("lieuId") Long lieuId,
            @Valid @RequestBody CreationAvisRequest demande) {

        var lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Lieu introuvable."
                ));

        Avis avis = new Avis();
        avis.setLieu(lieu);
        avis.setNote(demande.note());
        avis.setCommentaire(demande.commentaire().trim());
        avis.setAuteurId(demande.auteurId().trim());
        avis.setDateCreation(LocalDateTime.now());

        Avis enregistre = avisRepository.save(avis);
        URI emplacement = URI.create("/api/lieux/" + lieuId + "/avis/" + enregistre.getId());

        return ResponseEntity.created(emplacement).body(versDto(enregistre));
    }

    @PutMapping("/{avisId}")
    public AvisDto modifierAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId,
            @Valid @RequestBody ModificationAvisRequest demande) {

        Avis avis = trouverAvis(lieuId, avisId);
        avis.setNote(demande.note());
        avis.setCommentaire(demande.commentaire().trim());

        return versDto(avisRepository.save(avis));
    }

    @DeleteMapping("/{avisId}")
    public ResponseEntity<Void> supprimerAvis(
            @PathVariable("lieuId") Long lieuId,
            @PathVariable("avisId") Long avisId) {

        avisRepository.delete(trouverAvis(lieuId, avisId));
        return ResponseEntity.noContent().build();
    }

    private Avis trouverAvis(Long lieuId, Long avisId) {
        return avisRepository.findByIdAndLieu_Id(avisId, lieuId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Avis introuvable pour ce lieu."
                ));
    }

    private AvisDto versDto(Avis avis) {
        return new AvisDto(
                avis.getId(),
                avis.getNote(),
                avis.getCommentaire(),
                avis.getAuteurId(),
                avis.getDateCreation()
        );
    }

    public record CreationAvisRequest(
            @NotNull @Min(1) @Max(5) Integer note,
            @NotBlank @Size(max = 255) String commentaire,
            @NotBlank @Size(max = 255) String auteurId
    ) {}

    public record ModificationAvisRequest(
            @NotNull @Min(1) @Max(5) Integer note,
            @NotBlank @Size(max = 255) String commentaire
    ) {}

    public record AvisDto(
            Long id,
            Integer note,
            String commentaire,
            String auteurId,
            LocalDateTime dateCreation
    ) {}
}