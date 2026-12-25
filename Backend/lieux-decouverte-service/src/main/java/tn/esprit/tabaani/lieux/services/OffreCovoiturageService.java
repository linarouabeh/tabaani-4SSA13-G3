
package tn.esprit.tabaani.lieux.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;
import tn.esprit.tabaani.lieux.entities.EvenementTrajetTraite;
import tn.esprit.tabaani.lieux.repositories.OffreCovoiturageRepository;
import tn.esprit.tabaani.lieux.repositories.EvenementTrajetTraiteRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
public class OffreCovoiturageService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    OffreCovoiturageService.class
            );

    private static final ZoneId FUSEAU_TUNISIE =
            ZoneId.of("Africa/Tunis");

    private final OffreCovoiturageRepository offreRepository;

    private final EvenementTrajetTraiteRepository evenementRepository;

    private final TrajetEventValidator validator;

    private final VerrouA1Service verrouService;

    public OffreCovoiturageService(
            OffreCovoiturageRepository offreRepository,
            EvenementTrajetTraiteRepository evenementRepository,
            TrajetEventValidator validator,
            VerrouA1Service verrouService
    ) {
        this.offreRepository = offreRepository;
        this.evenementRepository = evenementRepository;
        this.validator = validator;
        this.verrouService = verrouService;
    }

    public enum ResultatTraitement {

        APPLIQUE,
        DOUBLON_IGNORE,
        VERSION_ANCIENNE_IGNOREE
    }

    // ==========================================
    // A1 - Traitement des événements RabbitMQ
    // ==========================================

    @Transactional
    public ResultatTraitement traiterEvenement(
            TrajetEvent event
    ) {

        // 1. Validation du contrat

        validator.valider(event);

        // 2. Verrouillage transactionnel

        verrouService.verrouillerEvenement(
                event.eventId()
        );

        verrouService.verrouillerTrajet(
                event.trajetId()
        );

        // 3. Vérification de l'idempotence

        Optional<EvenementTrajetTraite> evenementExistant =
                evenementRepository.findById(
                        event.eventId()
                );

        if (evenementExistant.isPresent()) {

            EvenementTrajetTraite existant =
                    evenementExistant.get();

            if (!existant.getTrajetId()
                    .equals(event.trajetId())
                    || !existant.getVersionEvenement()
                    .equals(event.version())
                    || existant.getEventType()
                    != event.eventType()) {

                throw new IllegalArgumentException(
                        "Collision EventId A1 : "
                                + event.eventId()
                );
            }

            log.info(
                    "A1 - Doublon ignoré : eventId={}, trajetId={}",
                    event.eventId(),
                    event.trajetId()
            );

            return ResultatTraitement.DOUBLON_IGNORE;
        }

        // 4. Recherche de l'offre locale

        Optional<OffreCovoiturage> offreExistante =
                offreRepository.findById(
                        event.trajetId()
                );

        // 5. Vérification de la version métier

        if (offreExistante.isPresent()
                && event.version()
                <= offreExistante.get().getDerniereVersion()) {

            evenementRepository.save(
                    new EvenementTrajetTraite(
                            event,
                            false
                    )
            );

            log.info(
                    "A1 - Version ancienne ignorée : "
                            + "trajetId={}, versionRecue={}, "
                            + "versionLocale={}",
                    event.trajetId(),
                    event.version(),
                    offreExistante.get()
                            .getDerniereVersion()
            );

            return ResultatTraitement
                    .VERSION_ANCIENNE_IGNOREE;
        }

        // 6. Création ou actualisation de l'offre

        OffreCovoiturage offre;

        if (offreExistante.isPresent()) {

            offre = offreExistante.get();

            offre.actualiser(event);

        } else {

            offre = new OffreCovoiturage(event);
        }

        offreRepository.save(offre);

        // 7. Enregistrement de l'événement traité

        evenementRepository.save(
                new EvenementTrajetTraite(
                        event,
                        true
                )
        );

        log.info(
                "A1 - Événement appliqué : "
                        + "eventId={}, type={}, trajetId={}, "
                        + "version={}, disponible={}",
                event.eventId(),
                event.eventType(),
                event.trajetId(),
                event.version(),
                offre.isOffreDisponible()
        );

        return ResultatTraitement.APPLIQUE;
    }

    // ==========================================
    // A1 - Recherche des offres compatibles
    // ==========================================

    @Transactional(readOnly = true)
    public List<OffreCovoiturage> rechercherOffres(
            String depart,
            String destination,
            Integer nombrePersonnes,
            LocalDateTime departMin,
            LocalDateTime arriveeMax,
            BigDecimal budget
    ) {

        validerRecherche(
                depart,
                destination,
                nombrePersonnes,
                departMin,
                arriveeMax,
                budget
        );

        LocalDateTime maintenant =
                LocalDateTime.now(FUSEAU_TUNISIE);

        List<OffreCovoiturage> offres =
                offreRepository.rechercherOffresDisponibles(
                        depart.trim(),
                        destination.trim(),
                        nombrePersonnes,
                        maintenant,
                        departMin,
                        arriveeMax,
                        TrajetEvent.Statut.PROGRAMME
                );

        return offres.stream()

                .filter(offre -> {

                    BigDecimal coutTotal =
                            offre.getPrixParPlace()
                                    .multiply(
                                            BigDecimal.valueOf(
                                                    nombrePersonnes
                                            )
                                    );

                    return coutTotal.compareTo(budget) <= 0;
                })

                .toList();
    }

    // ==========================================
    // A1 - Consultation d'une offre
    // ==========================================

    @Transactional(readOnly = true)
    public Optional<OffreCovoiturage> consulterOffre(
            Long trajetId
    ) {

        if (trajetId == null || trajetId <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant du trajet invalide."
            );
        }

        return offreRepository.findById(trajetId);
    }

    // ==========================================
    // Validation des critères de recherche
    // ==========================================

    private void validerRecherche(
            String depart,
            String destination,
            Integer nombrePersonnes,
            LocalDateTime departMin,
            LocalDateTime arriveeMax,
            BigDecimal budget
    ) {

        if (depart == null || depart.isBlank()
                || depart.length() > 255) {

            throw new IllegalArgumentException(
                    "Ville de départ invalide."
            );
        }

        if (destination == null || destination.isBlank()
                || destination.length() > 255) {

            throw new IllegalArgumentException(
                    "Ville de destination invalide."
            );
        }

        if (nombrePersonnes == null
                || nombrePersonnes <= 0) {

            throw new IllegalArgumentException(
                    "Nombre de personnes invalide."
            );
        }

        if (departMin == null
                || arriveeMax == null
                || !arriveeMax.isAfter(departMin)) {

            throw new IllegalArgumentException(
                    "Créneau de transport invalide."
            );
        }

        if (budget == null || budget.signum() < 0) {

            throw new IllegalArgumentException(
                    "Budget invalide."
            );
        }
    }
}
