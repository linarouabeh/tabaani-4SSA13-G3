package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.clients.CovoiturageClient;
import tn.esprit.tabaani.lieux.clients.LocationClient;
import tn.esprit.tabaani.lieux.dto.*;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.exceptions.CovoiturageIndisponibleException;
import tn.esprit.tabaani.lieux.exceptions.LocationIndisponibleException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class OptimisationTransportService {

    private final LieuRepository lieuRepository;
    private final CovoiturageClient covoiturageClient;
    private final LocationClient locationClient;
    private final OptimiseurTransport optimiseurTransport;

    public OptimisationTransportService(
            LieuRepository lieuRepository,
            CovoiturageClient covoiturageClient,
            LocationClient locationClient,
            OptimiseurTransport optimiseurTransport
    ) {
        this.lieuRepository = lieuRepository;
        this.covoiturageClient = covoiturageClient;
        this.locationClient = locationClient;
        this.optimiseurTransport = optimiseurTransport;
    }

    // Méthode principale d'optimisation

    public OptimisationTransportResponse optimiserTransport(
            Long lieuId,
            OptimisationTransportRequest demande
    ) {

        Lieu lieu = lieuRepository.findById(lieuId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Lieu introuvable."
                ));

        List<OptionTransportDto> offres = new ArrayList<>();

        List<String> avertissements = new ArrayList<>();

        // Communication avec Covoiturage

        boolean covoiturageDisponible =
                chargerCovoiturages(
                        demande,
                        offres,
                        avertissements
                );

        // Communication avec Location

        boolean locationDemandee =
                demande.nombreConducteursDisponibles() > 0;

        boolean locationDisponible = false;

        if (locationDemandee) {

            locationDisponible = chargerLocations(
                    demande,
                    offres,
                    avertissements
            );
        }

        // Vérification de la disponibilité des services

        if (!covoiturageDisponible && !locationDisponible) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Aucun service de transport utilisable "
                            + "n'est disponible actuellement."
            );
        }

        boolean resultatPartiel =
                !covoiturageDisponible
                        || (locationDemandee && !locationDisponible)
                        || !avertissements.isEmpty();

        // Informations supplémentaires

        avertissements.add(
                "La ville de destination est fournie par "
                        + "l'utilisateur et doit correspondre au lieu."
        );

        if (locationDemandee) {

            avertissements.add(
                    "Les frais de carburant et de péage "
                            + "ne sont pas inclus dans les devis."
            );
        }

        // Exécution de l'algorithme d'optimisation

        List<SolutionTransportDto> solutions =
                optimiseurTransport.optimiser(demande, offres);

        // Aucune solution compatible

        if (solutions.isEmpty()) {

            return construireReponseSansSolution(
                    lieu,
                    demande,
                    offres,
                    resultatPartiel,
                    avertissements
            );
        }

        // Meilleure solution selon la préférence

        SolutionTransportDto meilleureSolution =
                solutions.get(0);

        // Récupération des trois meilleures alternatives

        List<SolutionTransportDto> alternatives =
                solutions.stream()
                        .skip(1)
                        .limit(3)
                        .toList();

        // Recherche d'une solution de référence

        SolutionTransportDto reference =
                solutions.stream()
                        .filter(solution ->
                                solution.nombreVehicules() == 1)
                        .filter(solution ->
                                "LOCATION".equals(
                                        solution.typeSolution()
                                ))
                        .min(Comparator.comparing(
                                SolutionTransportDto::coutTotal
                        ))
                        .orElse(null);

        BigDecimal economieRealisee = BigDecimal.ZERO;

        String referenceComparaison =
                "Aucune location individuelle compatible "
                        + "avec les contraintes.";

        if (reference != null) {

            economieRealisee = reference.coutTotal()
                    .subtract(meilleureSolution.coutTotal())
                    .max(BigDecimal.ZERO);

            referenceComparaison =
                    "Location individuelle disponible à "
                            + reference.coutTotal().toPlainString()
                            + " DT";
        }

        String message = construireMessage(
                demande,
                meilleureSolution,
                economieRealisee,
                resultatPartiel
        );

        return new OptimisationTransportResponse(
                lieu.getId(),
                lieu.getNom(),
                demande.villeDepart(),
                demande.villeDestination(),
                demande.nombrePersonnes(),
                demande.preference(),
                true,
                meilleureSolution,
                alternatives,
                economieRealisee,
                referenceComparaison,
                resultatPartiel,
                List.copyOf(avertissements),
                message
        );
    }

    // Communication synchrone avec Covoiturage

    private boolean chargerCovoiturages(
            OptimisationTransportRequest demande,
            List<OptionTransportDto> offres,
            List<String> avertissements
    ) {

        try {

            List<TrajetDisponibleDto> trajets =
                    covoiturageClient.rechercherTrajetsDisponibles(
                            demande.villeDepart().trim(),
                            demande.villeDestination().trim(),
                            demande.departMin(),
                            demande.arriveeMax()
                    );

            if (trajets == null) {

                avertissements.add(
                        "Réponse invalide du service Covoiturage."
                );

                return false;
            }

            for (TrajetDisponibleDto trajet : trajets) {

                if (!trajetValide(trajet, demande)) {
                    continue;
                }

                OptionTransportDto option =
                        new OptionTransportDto(
                                trajet.id(),
                                "COVOITURAGE",
                                "Covoiturage de "
                                        + trajet.depart()
                                        + " vers "
                                        + trajet.destination(),
                                trajet.placesDisponibles(),
                                0,
                                trajet.prixParPlace(),
                                BigDecimal.ZERO,
                                trajet.dateDepart(),
                                trajet.dateArriveeEstimee()
                        );

                offres.add(option);
            }

            return true;

        } catch (CovoiturageIndisponibleException e) {

            avertissements.add(
                    "Service Covoiturage temporairement indisponible."
            );

            return false;

        } catch (FeignException e) {

            avertissements.add(
                    "Impossible de récupérer les covoiturages. "
                            + "Code Feign : " + e.status()
            );

            return false;
        }
    }

    // Vérification des trajets reçus

    private boolean trajetValide(
            TrajetDisponibleDto trajet,
            OptimisationTransportRequest demande
    ) {

        if (trajet == null
                || trajet.id() == null
                || trajet.depart() == null
                || trajet.destination() == null
                || trajet.dateDepart() == null
                || trajet.dateArriveeEstimee() == null
                || trajet.placesDisponibles() == null
                || trajet.prixParPlace() == null) {

            return false;
        }

        return "PROGRAMME".equalsIgnoreCase(trajet.statut())

                && trajet.placesDisponibles() > 0

                && trajet.prixParPlace().signum() >= 0

                && trajet.depart().trim().equalsIgnoreCase(
                demande.villeDepart().trim()
        )

                && trajet.destination().trim().equalsIgnoreCase(
                demande.villeDestination().trim()
        )

                && !trajet.dateDepart().isBefore(
                demande.departMin()
        )

                && !trajet.dateArriveeEstimee().isAfter(
                demande.arriveeMax()
        )

                && trajet.dateArriveeEstimee().isAfter(
                trajet.dateDepart()
        );
    }

    // Communication synchrone avec Location de voitures

    private boolean chargerLocations(
            OptimisationTransportRequest demande,
            List<OptionTransportDto> offres,
            List<String> avertissements
    ) {

        LocalDateTime heureArrivee =
                demande.departMin().plusMinutes(
                        demande.dureeTrajetVoitureMinutes()
                );

        // Une voiture ne permettrait pas d'arriver à temps

        if (heureArrivee.isAfter(demande.arriveeMax())) {
            return true;
        }

        try {

            List<VehiculeDisponibleDto> vehicules =
                    locationClient.rechercherVehiculesDisponibles(
                            demande.villeDepart().trim(),
                            "DISPONIBLE",
                            demande.departMin(),
                            demande.retourLocation()
                    );

            if (vehicules == null) {

                avertissements.add(
                        "Réponse invalide du service Location."
                );

                return false;
            }

            Set<Long> vehiculesTraites = new HashSet<>();

            int devisDemandes = 0;
            int devisEchoues = 0;

            for (VehiculeDisponibleDto vehicule : vehicules) {

                if (!vehiculeValide(vehicule, demande)) {
                    continue;
                }

                // Éviter les demandes de devis en double

                if (!vehiculesTraites.add(vehicule.id())) {
                    continue;
                }

                try {

                    devisDemandes++;

                    DevisLocationDto devis =
                            locationClient.obtenirDevis(
                                    vehicule.id(),
                                    demande.departMin(),
                                    demande.retourLocation()
                            );

                    if (devis == null
                            || !vehicule.id().equals(devis.vehicleId())
                            || devis.available() == null) {

                        devisEchoues++;

                        avertissements.add(
                                "Devis invalide pour le véhicule "
                                        + vehicule.id()
                        );

                        continue;
                    }

                    if (!devis.available()) {
                        continue;
                    }

                    if (devis.totalAmount() == null
                            || devis.totalAmount().signum() < 0
                            || devis.depositAmount() == null
                            || devis.depositAmount().signum() < 0) {

                        devisEchoues++;

                        avertissements.add(
                                "Tarification incomplète pour le véhicule "
                                        + vehicule.id()
                        );

                        continue;
                    }

                    OptionTransportDto option =
                            new OptionTransportDto(
                                    vehicule.id(),
                                    "LOCATION",
                                    vehicule.make()
                                            + " "
                                            + vehicule.model(),
                                    vehicule.seatingCapacity(),
                                    0,
                                    devis.totalAmount(),
                                    devis.depositAmount(),
                                    demande.departMin(),
                                    heureArrivee
                            );

                    offres.add(option);

                } catch (LocationIndisponibleException e) {

                    devisEchoues++;

                    avertissements.add(
                            "Devis indisponible pour le véhicule "
                                    + vehicule.id()
                    );

                } catch (FeignException e) {

                    devisEchoues++;

                    avertissements.add(
                            "Devis indisponible pour le véhicule "
                                    + vehicule.id()
                                    + " (code Feign : "
                                    + e.status() + ")"
                    );
                }
            }

            // Une liste vide reste une réponse valide

            return devisDemandes == 0
                    || devisEchoues < devisDemandes;

        } catch (LocationIndisponibleException e) {

            avertissements.add(
                    "Service Location temporairement indisponible."
            );

            return false;

        } catch (FeignException e) {

            avertissements.add(
                    "Impossible de récupérer les véhicules. "
                            + "Code Feign : " + e.status()
            );

            return false;
        }
    }

    // Vérification des véhicules reçus

    private boolean vehiculeValide(
            VehiculeDisponibleDto vehicule,
            OptimisationTransportRequest demande
    ) {

        if (vehicule == null
                || vehicule.id() == null
                || vehicule.city() == null
                || vehicule.make() == null
                || vehicule.model() == null
                || vehicule.seatingCapacity() == null) {

            return false;
        }

        return vehicule.seatingCapacity() > 0

                && "DISPONIBLE".equalsIgnoreCase(
                vehicule.status()
        )

                && vehicule.city().trim().equalsIgnoreCase(
                demande.villeDepart().trim()
        );
    }

    // Construction de la réponse sans solution

    private OptimisationTransportResponse
    construireReponseSansSolution(
            Lieu lieu,
            OptimisationTransportRequest demande,
            List<OptionTransportDto> offres,
            boolean resultatPartiel,
            List<String> avertissements
    ) {

        String message;

        if (offres.isEmpty()) {

            message = "Aucune offre disponible pour ces horaires "
                    + "et cette destination.";

        } else {

            message = "Aucune combinaison ne satisfait toutes "
                    + "les contraintes de budget, de capacité, "
                    + "de conducteurs et de séparation du groupe.";
        }

        if (resultatPartiel) {

            message += " La recherche est partielle en raison "
                    + "de certaines indisponibilités.";
        }

        return new OptimisationTransportResponse(
                lieu.getId(),
                lieu.getNom(),
                demande.villeDepart(),
                demande.villeDestination(),
                demande.nombrePersonnes(),
                demande.preference(),
                false,
                null,
                List.of(),
                BigDecimal.ZERO,
                "Aucune référence disponible.",
                resultatPartiel,
                List.copyOf(avertissements),
                message
        );
    }

    // Construction de la recommandation personnalisée

    private String construireMessage(
            OptimisationTransportRequest demande,
            SolutionTransportDto solution,
            BigDecimal economie,
            boolean resultatPartiel
    ) {

        String message = switch (demande.preference()) {

            case ECONOMIQUE ->
                    "Solution la plus économique parmi "
                            + "les offres analysées.";

            case PLUS_RAPIDE ->
                    "Solution permettant l'arrivée la plus rapide "
                            + "de tous les participants.";

            case GROUPE_ENSEMBLE ->
                    solution.nombreVehicules() == 1
                            ? "Tout le groupe peut voyager ensemble."
                            : "Aucun véhicule unique ne permet "
                            + "de satisfaire toutes les contraintes.";

            case MOINS_DE_VEHICULES ->
                    "Solution utilisant le minimum de véhicules.";
        };

        message += " Coût total : "
                + solution.coutTotal().toPlainString()
                + " DT.";

        message += " Coût par personne : "
                + solution.coutParPersonne().toPlainString()
                + " DT.";

        if (economie.signum() > 0) {

            message += " Économie estimée : "
                    + economie.toPlainString()
                    + " DT par rapport à une location individuelle.";
        }

        if (resultatPartiel) {

            message += " Attention, certaines offres "
                    + "n'ont pas pu être analysées.";
        }

        return message;
    }
}