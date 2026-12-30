package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;

import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.clients.CovoiturageClient;
import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.*;
import tn.esprit.tabaani.lieux.entities.FermetureLieu;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.exceptions.CovoiturageIndisponibleException;
import tn.esprit.tabaani.lieux.repositories.FermetureLieuRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@Service
public class RemplacementLieuService {

    private final ILieuService lieuService;
    private final LieuRepository lieuRepository;
    private final FermetureLieuRepository fermetureLieuRepository;
    private final VoyagesClient voyagesClient;
    private final CovoiturageClient covoiturageClient;

    private static final Comparator<AlternativeLieuDto> CLASSEMENT =
            Comparator.comparingLong(
                            AlternativeLieuDto::margeMinutes
                    ).reversed()
                    .thenComparing(
                            AlternativeLieuDto::coutTotalTransport
                    )
                    .thenComparingDouble(
                            AlternativeLieuDto::distanceLieuInitialKm
                    )
                    .thenComparing(
                            Comparator.comparingInt(
                                    AlternativeLieuDto::nombreTagsCommuns
                            ).reversed()
                    )
                    .thenComparing(AlternativeLieuDto::lieuId)
                    .thenComparing(AlternativeLieuDto::trajetId);

    public RemplacementLieuService(
            ILieuService lieuService,
            LieuRepository lieuRepository,
            FermetureLieuRepository fermetureLieuRepository,
            VoyagesClient voyagesClient,
            CovoiturageClient covoiturageClient
    ) {
        this.lieuService = lieuService;
        this.lieuRepository = lieuRepository;
        this.fermetureLieuRepository = fermetureLieuRepository;
        this.voyagesClient = voyagesClient;
        this.covoiturageClient = covoiturageClient;
    }

    // ==========================================
    // F4 - Remplacement intelligent d'un lieu
    // ==========================================

    public RemplacementLieuResponse rechercherRemplacement(
            Long lieuId,
            RemplacementLieuRequest demande
    ) {

        if (lieuId == null || lieuId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'identifiant du lieu doit être positif."
            );
        }

        Lieu lieuInitial =
                lieuService.afficherLieuParId(lieuId);

        Map<Long, RemplacementLieuRequest.AccesLieu> accesParLieu =
                verifierAcces(demande);

        // 1. Récupérer les étapes du voyage.

        List<EtapeDistanteDto> etapes =
                chargerEtapes(demande.voyageId());

        int index = trouverEtapeConcernee(etapes, demande);

        EtapeDistanteDto precedente = etapes.get(index - 1);
        EtapeDistanteDto concernee = etapes.get(index);
        EtapeDistanteDto suivante = etapes.get(index + 1);

        if (concernee.lieuId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Le service Voyages n'a pas fourni le lieu de l'étape."
            );
        }

        if (!lieuId.equals(concernee.lieuId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "L'étape concernée ne correspond pas au lieu à remplacer."
            );
        }

        // 2. Vérifier les horaires.

        LocalDateTime debutCreneau = precedente.dateDepart();
        LocalDateTime finCreneau = suivante.dateArrivee();

        LocalDateTime debutVisiteInitiale =
                concernee.dateArrivee();

        LocalDateTime finVisiteInitiale =
                concernee.dateDepart();

        verifierHoraires(
                debutCreneau,
                debutVisiteInitiale,
                finVisiteInitiale,
                finCreneau
        );

        long minutesDisponibles =
                Duration.between(
                        debutCreneau,
                        finCreneau
                ).toMinutes();

        // 3. Vérifier la fermeture du lieu initial.

        boolean lieuFerme =
                fermetureLieuRepository.compterFermetures(
                        lieuId,
                        debutVisiteInitiale,
                        finVisiteInitiale
                ) > 0;

        if (!lieuFerme) {

            return new RemplacementLieuResponse(
                    demande.voyageId(),
                    lieuInitial.getId(),
                    lieuInitial.getNom(),
                    false,
                    false,
                    debutCreneau,
                    finCreneau,
                    minutesDisponibles,
                    0,
                    null,
                    List.of(),
                    "Le lieu initial est disponible. "
                            + "Aucun remplacement nécessaire."
            );
        }

        if (lieuInitial.getCategorie() == null
                || lieuInitial.getCategorie().getId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Le lieu initial ne possède pas de catégorie valide."
            );
        }

        // 4. Rechercher les lieux de même catégorie.

        List<Lieu> candidats =
                lieuRepository.findByCategorie_IdAndIdNot(
                        lieuInitial.getCategorie().getId(),
                        lieuId
                );

        List<AlternativeLieuDto> alternatives =
                new ArrayList<>();

        Map<String, List<TrajetDisponibleDto>> cacheTrajets =
                new HashMap<>();

        Set<Long> tagsInitiaux =
                extraireIdsTags(lieuInitial);

        boolean accesManquant = false;
        boolean donneesInvalides = false;

        // 5. Étudier les candidats.

        for (Lieu candidat : candidats) {

            RemplacementLieuRequest.AccesLieu acces =
                    accesParLieu.get(candidat.getId());

            if (acces == null) {
                accesManquant = true;
                continue;
            }

            long dureeMinimale =
                    (long) acces.trajetArriveeVersLieuMinutes()
                            + demande.dureeVisiteMinutes()
                            + acces.trajetVersEtapeSuivanteMinutes();

            if (dureeMinimale > minutesDisponibles) {
                continue;
            }

            List<FermetureLieu> fermetures =
                    fermetureLieuRepository
                            .findByLieuIdOrderByDateDebutAsc(
                                    candidat.getId()
                            );

            LocalDateTime premiereVisitePossible =
                    trouverDebutDisponible(
                            debutCreneau.plusMinutes(
                                    acces.trajetArriveeVersLieuMinutes()
                            ),
                            demande.dureeVisiteMinutes(),
                            fermetures
                    );

            if (premiereVisitePossible
                    .plusMinutes(demande.dureeVisiteMinutes())
                    .plusMinutes(
                            acces.trajetVersEtapeSuivanteMinutes()
                    )
                    .isAfter(finCreneau)) {

                continue;
            }

            String destination =
                    acces.villeDestination().trim();

            String cle =
                    destination.toLowerCase(Locale.ROOT);

            // 6. Appel OpenFeign avec cache local.

            List<TrajetDisponibleDto> trajets =
                    cacheTrajets.computeIfAbsent(
                            cle,
                            k -> chargerTrajets(
                                    demande.villeDepart().trim(),
                                    destination,
                                    debutCreneau,
                                    finCreneau
                            )
                    );

            AlternativeLieuDto meilleurePourCeLieu = null;

            // Calculés une seule fois par candidat,
            // et uniquement si un trajet est réalisable.

            Double distance = null;
            Integer tagsCommuns = null;

            for (TrajetDisponibleDto trajet : trajets) {

                if (!structureTrajetValide(trajet)) {
                    donneesInvalides = true;
                    continue;
                }

                if (!trajetCompatible(
                        trajet,
                        demande,
                        destination,
                        debutCreneau,
                        finCreneau
                )) {
                    continue;
                }

                // 7. Vérifier le budget.

                BigDecimal coutTotal =
                        trajet.prixParPlace().multiply(
                                BigDecimal.valueOf(
                                        demande.nombrePersonnes()
                                )
                        );

                if (coutTotal.compareTo(
                        demande.budgetTransport()
                ) > 0) {
                    continue;
                }

                // 8. Calculer les horaires de visite.

                LocalDateTime arriveeLieu =
                        trajet.dateArriveeEstimee()
                                .plusMinutes(
                                        acces.trajetArriveeVersLieuMinutes()
                                );

                LocalDateTime debutVisite =
                        trouverDebutDisponible(
                                arriveeLieu,
                                demande.dureeVisiteMinutes(),
                                fermetures
                        );

                LocalDateTime finVisite =
                        debutVisite.plusMinutes(
                                demande.dureeVisiteMinutes()
                        );

                LocalDateTime arriveeEtapeSuivante =
                        finVisite.plusMinutes(
                                acces.trajetVersEtapeSuivanteMinutes()
                        );

                if (arriveeEtapeSuivante.isAfter(finCreneau)) {
                    continue;
                }

                long margeMinutes =
                        Duration.between(
                                arriveeEtapeSuivante,
                                finCreneau
                        ).toMinutes();

                // 9. Distance et similarité.

                if (distance == null) {
                    distance = calculerDistanceKm(
                            lieuInitial,
                            candidat
                    );
                }

                if (tagsCommuns == null) {

                    tagsCommuns = (int) extraireIdsTags(candidat)
                            .stream()
                            .filter(tagsInitiaux::contains)
                            .count();
                }

                // 10. Construire l'alternative.

                AlternativeLieuDto alternative =
                        new AlternativeLieuDto(
                                candidat.getId(),
                                candidat.getNom(),
                                candidat.getAdresse(),
                                candidat.getCategorie().getNom(),

                                trajet.id(),
                                trajet.depart(),
                                trajet.destination(),
                                trajet.dateDepart(),
                                trajet.dateArriveeEstimee(),
                                trajet.placesDisponibles(),
                                trajet.prixParPlace(),
                                coutTotal,

                                debutVisite,
                                finVisite,
                                arriveeEtapeSuivante,

                                margeMinutes,
                                distance,
                                tagsCommuns
                        );

                if (meilleurePourCeLieu == null
                        || CLASSEMENT.compare(
                        alternative,
                        meilleurePourCeLieu
                ) < 0) {

                    meilleurePourCeLieu = alternative;
                }
            }

            if (meilleurePourCeLieu != null) {
                alternatives.add(meilleurePourCeLieu);
            }
        }

        // 11. Classer les alternatives.

        alternatives.sort(CLASSEMENT);

        boolean remplacementTrouve =
                !alternatives.isEmpty();

        AlternativeLieuDto meilleureAlternative =
                remplacementTrouve
                        ? alternatives.get(0)
                        : null;

        String message;

        if (remplacementTrouve) {

            message = "Un lieu de remplacement compatible "
                    + "avec votre programme a été trouvé.";

        } else {

            message = "Aucun remplacement compatible "
                    + "avec les horaires, les places disponibles "
                    + "et le budget parmi les lieux évalués.";
        }

        if (accesManquant) {

            message += " Certains lieux n'ont pas pu être évalués "
                    + "car leurs informations d'accès sont absentes.";
        }

        if (donneesInvalides) {

            message += " Certains trajets invalides "
                    + "ont été ignorés. La recherche peut être incomplète.";
        }

        return new RemplacementLieuResponse(
                demande.voyageId(),
                lieuInitial.getId(),
                lieuInitial.getNom(),
                true,
                remplacementTrouve,
                debutCreneau,
                finCreneau,
                minutesDisponibles,
                alternatives.size(),
                meilleureAlternative,
                List.copyOf(alternatives),
                message
        );
    }

    // ==========================================
    // Validation des accès
    // ==========================================

    private Map<Long, RemplacementLieuRequest.AccesLieu> verifierAcces(
            RemplacementLieuRequest demande
    ) {

        if (demande == null
                || !demande.isEtapesDistinctes()
                || demande.accesLieux() == null
                || demande.accesLieux().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La demande de remplacement est invalide."
            );
        }

        Map<Long, RemplacementLieuRequest.AccesLieu> resultat =
                new HashMap<>();

        for (RemplacementLieuRequest.AccesLieu acces
                : demande.accesLieux()) {

            if (acces == null
                    || acces.lieuId() == null
                    || acces.lieuId() <= 0
                    || acces.villeDestination() == null
                    || acces.villeDestination().isBlank()
                    || acces.trajetArriveeVersLieuMinutes() == null
                    || acces.trajetArriveeVersLieuMinutes() < 0
                    || acces.trajetVersEtapeSuivanteMinutes() == null
                    || acces.trajetVersEtapeSuivanteMinutes() < 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Les informations d'accès sont invalides."
                );
            }

            if (resultat.putIfAbsent(
                    acces.lieuId(),
                    acces
            ) != null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Chaque lieu doit avoir un seul accès."
                );
            }
        }

        return resultat;
    }

    // ==========================================
    // OpenFeign - Voyages
    // ==========================================

    private List<EtapeDistanteDto> chargerEtapes(
            Long voyageId
    ) {

        List<EtapeDistanteDto> etapes;

        try {

            etapes = voyagesClient.listerEtapes(voyageId);

        } catch (RuntimeException e) {

            throw traduireErreurDistante(e, "Voyages");
        }

        if (etapes == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Le service Voyages a renvoyé une réponse vide."
            );
        }

        Set<Long> ids = new HashSet<>();
        Set<Integer> ordres = new HashSet<>();

        for (EtapeDistanteDto etape : etapes) {

            if (etape == null
                    || etape.id() == null
                    || etape.id() <= 0
                    || etape.ordre() == null
                    || etape.ordre() < 0
                    || !ids.add(etape.id())
                    || !ordres.add(etape.ordre())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Les étapes reçues de Voyages sont invalides."
                );
            }
        }

        return etapes.stream()
                .sorted(
                        Comparator.comparing(
                                EtapeDistanteDto::ordre
                        )
                )
                .toList();
    }

    // ==========================================
    // Vérification des étapes consécutives
    // ==========================================

    private int trouverEtapeConcernee(
            List<EtapeDistanteDto> etapes,
            RemplacementLieuRequest demande
    ) {

        for (int i = 1; i < etapes.size() - 1; i++) {

            if (Objects.equals(
                    demande.etapePrecedenteId(),
                    etapes.get(i - 1).id()
            ) && Objects.equals(
                    demande.etapeConcerneeId(),
                    etapes.get(i).id()
            ) && Objects.equals(
                    demande.etapeSuivanteId(),
                    etapes.get(i + 1).id()
            )) {

                return i;
            }
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Les trois étapes doivent être consécutives "
                        + "et appartenir au même voyage."
        );
    }

    // ==========================================
    // Vérification des horaires
    // ==========================================

    private void verifierHoraires(
            LocalDateTime debutCreneau,
            LocalDateTime debutVisite,
            LocalDateTime finVisite,
            LocalDateTime finCreneau
    ) {

        if (debutCreneau == null
                || debutVisite == null
                || finVisite == null
                || finCreneau == null
                || debutVisite.isBefore(debutCreneau)
                || !finVisite.isAfter(debutVisite)
                || finCreneau.isBefore(finVisite)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Les horaires du voyage sont incohérents "
                            + "ou incomplets."
            );
        }
    }

    // ==========================================
    // OpenFeign - Covoiturage
    // ==========================================

    private List<TrajetDisponibleDto> chargerTrajets(
            String depart,
            String destination,
            LocalDateTime departMin,
            LocalDateTime arriveeMax
    ) {

        List<TrajetDisponibleDto> trajets;

        try {

            trajets = covoiturageClient
                    .rechercherTrajetsDisponibles(
                            depart,
                            destination,
                            departMin,
                            arriveeMax
                    );

        } catch (RuntimeException e) {

            throw traduireErreurDistante(
                    e,
                    "Covoiturage"
            );
        }

        if (trajets == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Réponse invalide du service Covoiturage."
            );
        }

        if (!trajets.isEmpty()
                && trajets.stream().noneMatch(
                this::structureTrajetValide
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Tous les trajets reçus sont invalides."
            );
        }

        return trajets;
    }

    // ==========================================
    // Validation des données distantes
    // ==========================================

    private boolean structureTrajetValide(
            TrajetDisponibleDto trajet
    ) {

        return trajet != null
                && trajet.id() != null
                && trajet.id() > 0
                && trajet.depart() != null
                && !trajet.depart().isBlank()
                && trajet.destination() != null
                && !trajet.destination().isBlank()
                && trajet.dateDepart() != null
                && trajet.dateArriveeEstimee() != null
                && trajet.dateArriveeEstimee()
                .isAfter(trajet.dateDepart())
                && trajet.placesDisponibles() != null
                && trajet.placesDisponibles() >= 0
                && trajet.prixParPlace() != null
                && trajet.prixParPlace().signum() >= 0
                && trajet.statut() != null
                && !trajet.statut().isBlank();
    }

    // ==========================================
    // Compatibilité métier du trajet
    // ==========================================

    private boolean trajetCompatible(
            TrajetDisponibleDto trajet,
            RemplacementLieuRequest demande,
            String destination,
            LocalDateTime debutCreneau,
            LocalDateTime finCreneau
    ) {

        return trajet.depart().trim()
                .equalsIgnoreCase(
                        demande.villeDepart().trim()
                )

                && trajet.destination().trim()
                .equalsIgnoreCase(destination)

                && "PROGRAMME".equalsIgnoreCase(
                trajet.statut().trim()
        )

                && trajet.placesDisponibles()
                >= demande.nombrePersonnes()

                && !trajet.dateDepart()
                .isBefore(debutCreneau)

                && !trajet.dateArriveeEstimee()
                .isAfter(finCreneau);
    }

    // ==========================================
    // Recherche d'un créneau disponible
    // ==========================================

    private LocalDateTime trouverDebutDisponible(
            LocalDateTime arrivee,
            int dureeVisiteMinutes,
            List<FermetureLieu> fermetures
    ) {

        LocalDateTime debut = arrivee;

        for (FermetureLieu fermeture : fermetures) {

            LocalDateTime fin =
                    debut.plusMinutes(dureeVisiteMinutes);

            boolean chevauchement =
                    fermeture.getDateDebut().isBefore(fin)
                            && fermeture.getDateFin().isAfter(debut);

            if (chevauchement) {

                debut = fermeture.getDateFin();
            }
        }

        return debut;
    }

    // ==========================================
    // Distance Haversine
    // ==========================================

    private double calculerDistanceKm(
            Lieu lieuInitial,
            Lieu candidat
    ) {

        if (!coordonneesValides(
                lieuInitial.getLatitude(),
                lieuInitial.getLongitude()
        ) || !coordonneesValides(
                candidat.getLatitude(),
                candidat.getLongitude()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Les coordonnées géographiques sont invalides."
            );
        }

        final double rayonTerre = 6371.0;

        double lat1 = Math.toRadians(
                lieuInitial.getLatitude()
        );

        double lon1 = Math.toRadians(
                lieuInitial.getLongitude()
        );

        double lat2 = Math.toRadians(
                candidat.getLatitude()
        );

        double lon2 = Math.toRadians(
                candidat.getLongitude()
        );

        double deltaLat = lat2 - lat1;
        double deltaLon = lon2 - lon1;

        double a =
                Math.pow(Math.sin(deltaLat / 2), 2)
                        + Math.cos(lat1)
                        * Math.cos(lat2)
                        * Math.pow(Math.sin(deltaLon / 2), 2);

        a = Math.max(0.0, Math.min(1.0, a));

        double c = 2 * Math.atan2(
                Math.sqrt(a),
                Math.sqrt(1 - a)
        );

        return Math.round(
                rayonTerre * c * 100.0
        ) / 100.0;
    }

    private boolean coordonneesValides(
            Double latitude,
            Double longitude
    ) {

        return latitude != null
                && longitude != null
                && Double.isFinite(latitude)
                && Double.isFinite(longitude)
                && latitude >= -90
                && latitude <= 90
                && longitude >= -180
                && longitude <= 180;
    }

    // ==========================================
    // Extraction des tags
    // ==========================================

    private Set<Long> extraireIdsTags(Lieu lieu) {

        if (lieu.getTags() == null) {
            return Set.of();
        }

        return lieu.getTags()
                .stream()
                .filter(Objects::nonNull)
                .map(Tag::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    // ==========================================
    // Gestion OpenFeign et Resilience4j
    // ==========================================

    private ResponseStatusException traduireErreurDistante(
            RuntimeException exception,
            String service
    ) {

        Throwable cause = exception;

        boolean indisponible = false;
        boolean erreurFeign = false;
        boolean voyageIntrouvable = false;

        Set<Throwable> causesVisitees =
                Collections.newSetFromMap(
                        new IdentityHashMap<>()
                );

        while (cause != null
                && causesVisitees.add(cause)) {

            if (cause instanceof FeignException.NotFound
                    && "Voyages".equals(service)) {

                voyageIntrouvable = true;
            }

            if (cause instanceof RetryableException
                    || cause instanceof FeignException.ServiceUnavailable
                    || cause instanceof CallNotPermittedException
                    || cause instanceof TimeoutException
                    || cause instanceof CovoiturageIndisponibleException) {

                indisponible = true;
            }

            if (cause instanceof FeignException
                    || cause instanceof NoFallbackAvailableException) {

                erreurFeign = true;
            }

            cause = cause.getCause();
        }

        if (indisponible) {

            return new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service " + service
                            + " est temporairement indisponible.",
                    exception
            );
        }

        if (voyageIntrouvable) {

            return new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Voyage introuvable.",
                    exception
            );
        }

        if (erreurFeign) {

            return new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "La communication avec le service "
                            + service + " a échoué.",
                    exception
            );
        }

        throw exception;
    }
}