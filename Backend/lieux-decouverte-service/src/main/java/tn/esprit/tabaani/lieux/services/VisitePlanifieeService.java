package tn.esprit.tabaani.lieux.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.dto.VisitePlanifieeResponse;
import tn.esprit.tabaani.lieux.entities.*;
import tn.esprit.tabaani.lieux.repositories.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class VisitePlanifieeService {

    private final VisitePlanifieeRepository visiteRepository;
    private final TrajetAnnuleRepository trajetAnnuleRepository;
    private final LieuRepository lieuRepository;
    private final VerrouTrajetService verrouTrajetService;

    public VisitePlanifieeService(
            VisitePlanifieeRepository visiteRepository,
            TrajetAnnuleRepository trajetAnnuleRepository,
            LieuRepository lieuRepository,
            VerrouTrajetService verrouTrajetService
    ) {
        this.visiteRepository = visiteRepository;
        this.trajetAnnuleRepository = trajetAnnuleRepository;
        this.lieuRepository = lieuRepository;
        this.verrouTrajetService = verrouTrajetService;
    }

    // ==========================================
    // Enregistrement d'une visite confirmée
    // ==========================================

    @Transactional
    public VisitePlanifiee confirmerVisite(
            Long lieuId,
            Long voyageId,
            Long etapeId,
            LocalDateTime dateDebut,
            LocalDateTime dateFin,
            Set<Long> trajetIds
    ) {

        if (lieuId == null || lieuId <= 0
                || voyageId == null || voyageId <= 0
                || etapeId == null || etapeId <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identifiants de la visite invalides."
            );
        }

        if (dateDebut == null
                || dateFin == null
                || !dateFin.isAfter(dateDebut)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Créneau de visite invalide."
            );
        }

        if (trajetIds == null
                || trajetIds.isEmpty()
                || trajetIds.stream().anyMatch(
                id -> id == null || id <= 0
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Identifiants des trajets invalides."
            );
        }

        Lieu lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Lieu introuvable."
                        )
                );

        Set<Long> trajets = new HashSet<>(trajetIds);

        // Verrouillage dans un ordre déterministe.

        verrouTrajetService.verrouillerTrajets(trajets);

        // Vérification après acquisition des verrous.

        boolean trajetDejaAnnule = trajets.stream()
                .anyMatch(trajetAnnuleRepository::existsById);

        VisitePlanifiee visite = new VisitePlanifiee();

        visite.setLieu(lieu);
        visite.setVoyageId(voyageId);
        visite.setEtapeId(etapeId);
        visite.setDateDebut(dateDebut);
        visite.setDateFin(dateFin);
        visite.setTrajetIds(trajets);

        visite.setStatutTransport(
                trajetDejaAnnule
                        ? StatutTransport.A_REVOIR
                        : StatutTransport.CONFIRME
        );

        return visiteRepository.save(visite);
    }

    // ==========================================
    // F7 - Traitement d'un trajet annulé
    // ==========================================

    @Transactional
    public int traiterTrajetAnnule(
            TrajetAnnuleEvent event
    ) {

        // 1. Validation de l'événement

        if (event == null
                || event.eventId() == null
                || event.eventId().isBlank()
                || event.trajetId() == null
                || event.trajetId() <= 0
                || event.datePublication() == null
                || !"TRAJET_ANNULE".equals(
                event.typeEvenement()
        )) {

            throw new IllegalArgumentException(
                    "Événement TrajetAnnule invalide."
            );
        }

        // 2. Verrouiller l'événement avant le trajet.
        // Toujours respecter cet ordre.

        verrouTrajetService.verrouillerEvenement(
                event.eventId()
        );

        verrouTrajetService.verrouillerTrajet(
                event.trajetId()
        );

        // 3. Distinguer doublon et collision EventId

        Optional<TrajetAnnule> annulationExistante =
                trajetAnnuleRepository.findByEventId(
                        event.eventId()
                );

        if (annulationExistante.isPresent()) {

            TrajetAnnule existante =
                    annulationExistante.get();

            // Même EventId mais trajet différent :
            // événement incohérent, rejet sans retry.

            if (!existante.getTrajetId().equals(
                    event.trajetId()
            )) {

                throw new IllegalArgumentException(
                        "Collision EventId : "
                                + event.eventId()
                                + " est déjà associé au trajet "
                                + existante.getTrajetId()
                                + " et non au trajet "
                                + event.trajetId()
                                + "."
                );
            }

            // Véritable doublon.

            return 0;
        }

        // 4. Vérifier si le trajet est déjà annulé
        // avec un autre EventId.

        if (trajetAnnuleRepository.existsById(
                event.trajetId()
        )) {

            return 0;
        }

        // 5. Mémoriser l'annulation

        TrajetAnnule annulation = new TrajetAnnule(
                event.trajetId(),
                event.eventId(),
                event.motif(),
                event.datePublication()
        );

        trajetAnnuleRepository.save(annulation);

        // 6. Rechercher et verrouiller les visites
        // concernées par l'annulation

        List<VisitePlanifiee> visites =
                visiteRepository.findByTrajetIdForUpdate(
                        event.trajetId()
                );

        int nombreVisitesModifiees = 0;

        // 7. Modifier uniquement le statut du transport

        for (VisitePlanifiee visite : visites) {

            if (visite.getStatutTransport()
                    != StatutTransport.A_REVOIR) {

                visite.setStatutTransport(
                        StatutTransport.A_REVOIR
                );

                nombreVisitesModifiees++;
            }
        }

        // Dirty Checking JPA :
        // les modifications sont persistées au commit.

        return nombreVisitesModifiees;
    }

    // ==========================================
    // Enregistrer une visite et retourner son DTO
    // ==========================================

    @Transactional
    public VisitePlanifieeResponse enregistrerVisite(
            Long lieuId,
            Long voyageId,
            Long etapeId,
            LocalDateTime dateDebut,
            LocalDateTime dateFin,
            Set<Long> trajetIds
    ) {

        VisitePlanifiee visite = confirmerVisite(
                lieuId,
                voyageId,
                etapeId,
                dateDebut,
                dateFin,
                trajetIds
        );

        return convertirEnDto(visite);
    }

    // ==========================================
    // Consulter une visite par son identifiant
    // ==========================================

    @Transactional(readOnly = true)
    public VisitePlanifieeResponse consulterVisite(
            Long id
    ) {

        VisitePlanifiee visite = visiteRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Visite introuvable."
                        )
                );

        return convertirEnDto(visite);
    }

    // ==========================================
    // Conversion manuelle Entité vers DTO
    // ==========================================

    private VisitePlanifieeResponse convertirEnDto(
            VisitePlanifiee visite
    ) {

        return new VisitePlanifieeResponse(
                visite.getId(),
                visite.getLieu().getId(),
                visite.getVoyageId(),
                visite.getEtapeId(),
                visite.getDateDebut(),
                visite.getDateFin(),
                Set.copyOf(visite.getTrajetIds()),
                visite.getStatutTransport()
        );
    }
}