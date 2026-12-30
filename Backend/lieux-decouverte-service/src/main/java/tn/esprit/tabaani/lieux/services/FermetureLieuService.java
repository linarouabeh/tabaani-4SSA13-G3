package tn.esprit.tabaani.lieux.services;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.LieuFermeEvent;

import tn.esprit.tabaani.lieux.entities.FermetureLieu;
import tn.esprit.tabaani.lieux.entities.Lieu;

import tn.esprit.tabaani.lieux.repositories.FermetureLieuRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class FermetureLieuService {

    private final FermetureLieuRepository fermetureLieuRepository;

    private final ILieuService lieuService;

    private final EntityManager entityManager;

    private final OutboxService outboxService;

    // ==========================================
    // Injection des dépendances
    // ==========================================

    public FermetureLieuService(
            FermetureLieuRepository fermetureLieuRepository,
            ILieuService lieuService,
            EntityManager entityManager,
            OutboxService outboxService
    ) {

        this.fermetureLieuRepository =
                fermetureLieuRepository;

        this.lieuService = lieuService;

        this.entityManager = entityManager;

        this.outboxService = outboxService;
    }

    // ==========================================
    // DTO de la demande
    // ==========================================

    public record Demande(

            @NotNull(
                    message = "La date de début est obligatoire"
            )
            LocalDateTime dateDebut,

            @NotNull(
                    message = "La date de fin est obligatoire"
            )
            LocalDateTime dateFin,

            @NotBlank(
                    message = "Le motif est obligatoire"
            )
            @Size(
                    max = 500,
                    message = "Le motif ne doit pas dépasser 500 caractères"
            )
            String motif

    ) {
    }

    // ==========================================
    // DTO de la réponse
    // ==========================================

    public record Resultat(

            Long id,

            Long lieuId,

            String nomLieu,

            LocalDateTime dateDebut,

            LocalDateTime dateFin,

            String motif

    ) {
    }

    // ==========================================
    // DTO de disponibilité
    // ==========================================

    public record Disponibilite(

            Long lieuId,

            String nomLieu,

            LocalDateTime debut,

            LocalDateTime fin,

            boolean disponible,

            String message

    ) {
    }

    // ==========================================
    // F4 - Déclarer une fermeture temporaire
    // F6 - Transactional Outbox
    // ==========================================

    public Resultat ajouterFermeture(
            Long lieuId,
            Demande demande
    ) {

        // 1. Vérification de la demande

        if (demande == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La demande est obligatoire."
            );
        }

        verifierDates(
                demande.dateDebut(),
                demande.dateFin()
        );

        if (demande.motif() == null
                || demande.motif().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le motif est obligatoire."
            );
        }

        if (demande.motif().length() > 500) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le motif ne doit pas dépasser 500 caractères."
            );
        }

        // 2. Verrouillage pessimiste du lieu

        Lieu lieu = entityManager.find(
                Lieu.class,
                lieuId,
                LockModeType.PESSIMISTIC_WRITE
        );

        if (lieu == null) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Lieu introuvable."
            );
        }

        // 3. Vérification du chevauchement

        long nombreFermetures =
                fermetureLieuRepository.compterFermetures(
                        lieuId,
                        demande.dateDebut(),
                        demande.dateFin()
                );

        if (nombreFermetures > 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Une fermeture existe déjà pendant cette période."
            );
        }

        // 4. Création de la fermeture

        FermetureLieu fermeture = new FermetureLieu();

        fermeture.setLieu(lieu);

        fermeture.setDateDebut(
                demande.dateDebut()
        );

        fermeture.setDateFin(
                demande.dateFin()
        );

        fermeture.setMotif(
                demande.motif().trim()
        );

        // 5. Enregistrement dans PostgreSQL

        FermetureLieu fermetureEnregistree =
                fermetureLieuRepository.save(fermeture);

        // ==========================================
        // F6 - Construction de l'événement
        // ==========================================

        LieuFermeEvent evenement = new LieuFermeEvent(

                UUID.randomUUID().toString(),

                "LIEU_FERME_TEMPORAIREMENT",

                fermetureEnregistree.getId(),

                lieu.getId(),

                lieu.getNom(),

                fermetureEnregistree.getDateDebut(),

                fermetureEnregistree.getDateFin(),

                fermetureEnregistree.getMotif(),

                LocalDateTime.now()
        );

        // ==========================================
        // F6 - Enregistrement dans l'Outbox
        //
        // La fermeture et son événement sont
        // enregistrés dans la même transaction.
        //
        // OutboxPublisher publiera ensuite
        // automatiquement vers RabbitMQ.
        // ==========================================

        outboxService.enregistrerEvenement(
                evenement.eventId(),
                evenement.typeEvenement(),
                RabbitMQConfig.LIEU_FERME_QUEUE,
                evenement
        );

        // 6. Retour du résultat au frontend

        return convertirEnResultat(
                fermetureEnregistree
        );
    }

    // ==========================================
    // Consulter les fermetures d'un lieu
    // ==========================================

    @Transactional(readOnly = true)
    public List<Resultat> afficherFermetures(
            Long lieuId
    ) {

        lieuService.afficherLieuParId(lieuId);

        return fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(lieuId)
                .stream()
                .map(this::convertirEnResultat)
                .toList();
    }

    // ==========================================
    // Vérifier la disponibilité d'un lieu
    // ==========================================

    @Transactional(readOnly = true)
    public Disponibilite verifierDisponibilite(
            Long lieuId,
            LocalDateTime debut,
            LocalDateTime fin
    ) {

        verifierDates(debut, fin);

        Lieu lieu =
                lieuService.afficherLieuParId(lieuId);

        long nombreFermetures =
                fermetureLieuRepository.compterFermetures(
                        lieuId,
                        debut,
                        fin
                );

        boolean disponible =
                nombreFermetures == 0;

        String message = disponible
                ? "Aucune fermeture enregistrée pendant cette période."
                : "Ce lieu est temporairement fermé pendant cette période.";

        return new Disponibilite(
                lieuId,
                lieu.getNom(),
                debut,
                fin,
                disponible,
                message
        );
    }

    // ==========================================
    // Supprimer une fermeture
    // ==========================================

    public void supprimerFermeture(
            Long lieuId,
            Long fermetureId
    ) {

        lieuService.afficherLieuParId(lieuId);

        FermetureLieu fermeture =
                fermetureLieuRepository.findById(fermetureId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Fermeture introuvable."
                                )
                        );

        if (!fermeture.getLieu().getId().equals(lieuId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Cette fermeture n'appartient pas à ce lieu."
            );
        }

        fermetureLieuRepository.delete(fermeture);
    }

    // ==========================================
    // Validation des dates
    // ==========================================

    private void verifierDates(
            LocalDateTime debut,
            LocalDateTime fin
    ) {

        if (debut == null || fin == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Les dates sont obligatoires."
            );
        }

        if (!fin.isAfter(debut)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La date de fin doit être postérieure à la date de début."
            );
        }
    }

    // ==========================================
    // Conversion manuelle Entité vers DTO
    // ==========================================

    private Resultat convertirEnResultat(
            FermetureLieu fermeture
    ) {

        return new Resultat(
                fermeture.getId(),
                fermeture.getLieu().getId(),
                fermeture.getLieu().getNom(),
                fermeture.getDateDebut(),
                fermeture.getDateFin(),
                fermeture.getMotif()
        );
    }
}