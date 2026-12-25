package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.EtapeDistanteDto;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeoutException;

@Service
public class CompatibiliteItineraireService {

    private final ILieuService lieuService;
    private final VoyagesClient voyagesClient;

    public CompatibiliteItineraireService(
            ILieuService lieuService,
            VoyagesClient voyagesClient
    ) {
        this.lieuService = lieuService;
        this.voyagesClient = voyagesClient;
    }

    // ==========================================
    // DTO de la demande
    // ==========================================

    public record Demande(

            @NotNull
            @Positive
            Long voyageId,

            @NotNull
            @Positive
            Long etapePrecedenteId,

            @NotNull
            @Positive
            Long etapeSuivanteId,

            @NotNull
            @Positive
            Integer dureeVisiteMinutes,

            @NotNull
            @PositiveOrZero
            Integer trajetVersLieuMinutes,

            @NotNull
            @PositiveOrZero
            Integer trajetVersEtapeSuivanteMinutes

    ) {}

    // ==========================================
    // DTO du résultat
    // ==========================================

    public record Resultat(

            Long lieuId,

            Long voyageId,

            boolean compatible,

            long minutesDisponibles,

            long minutesNecessaires,

            long minutesManquantes,

            LocalDateTime debutVisitePropose,

            LocalDateTime finVisitePropose

    ) {}

    // ==========================================
    // F1 - Vérification de la compatibilité
    // ==========================================

    public Resultat verifier(Long lieuId, Demande demande) {

        // Vérification de l'existence du lieu

        lieuService.afficherLieuParId(lieuId);

        // Communication synchrone avec Voyages

        List<EtapeDistanteDto> etapes =
                chargerEtapes(demande.voyageId());

        // Vérification de la réponse distante

        if (etapes == null || etapes.stream().anyMatch(
                etape -> etape == null
                        || etape.id() == null
                        || etape.ordre() == null
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Le service Voyages a retourné une réponse invalide."
            );
        }

        // Vérification des identifiants dupliqués

        if (etapes.stream()
                .map(EtapeDistanteDto::id)
                .distinct()
                .count() != etapes.size()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Le service Voyages a retourné des étapes dupliquées."
            );
        }

        // Vérification des ordres dupliqués

        if (etapes.stream()
                .map(EtapeDistanteDto::ordre)
                .distinct()
                .count() != etapes.size()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "L'ordre des étapes retournées par Voyages est invalide."
            );
        }

        // Tri automatique des étapes

        etapes = etapes.stream()
                .sorted(Comparator.comparing(
                        EtapeDistanteDto::ordre
                ))
                .toList();

        // Vérification du nombre d'étapes

        if (etapes.size() < 2) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le voyage doit contenir au moins deux étapes."
            );
        }

        // Vérification des identifiants sélectionnés

        if (demande.etapePrecedenteId()
                .equals(demande.etapeSuivanteId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Les deux étapes doivent être différentes."
            );
        }

        // Recherche de l'étape précédente

        int index = 0;

        while (index < etapes.size()
                && !demande.etapePrecedenteId()
                .equals(etapes.get(index).id())) {

            index++;
        }

        // Vérification de l'ordre des étapes

        if (index + 1 >= etapes.size()
                || !demande.etapeSuivanteId()
                .equals(etapes.get(index + 1).id())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sélectionne deux étapes consécutives "
                            + "du même voyage, dans l'ordre."
            );
        }

        // Récupération des horaires

        LocalDateTime depart =
                etapes.get(index).dateDepart();

        LocalDateTime arrivee =
                etapes.get(index + 1).dateArrivee();

        // Vérification de la cohérence des horaires

        if (depart == null
                || arrivee == null
                || arrivee.isBefore(depart)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Les horaires des étapes sont incomplets "
                            + "ou incohérents."
            );
        }

        // Calcul du temps disponible

        long disponibles =
                Duration.between(depart, arrivee).toMinutes();

        // Calcul du temps nécessaire

        long necessaires =
                (long) demande.trajetVersLieuMinutes()
                        + demande.dureeVisiteMinutes()
                        + demande.trajetVersEtapeSuivanteMinutes();

        // Calcul du temps manquant

        long manquantes =
                Math.max(0, necessaires - disponibles);

        boolean compatible = manquantes == 0;

        // Proposition des horaires de visite

        LocalDateTime debut = compatible
                ? depart.plusMinutes(
                demande.trajetVersLieuMinutes()
        )
                : null;

        LocalDateTime fin = compatible
                ? debut.plusMinutes(
                demande.dureeVisiteMinutes()
        )
                : null;

        // Construction du résultat

        return new Resultat(
                lieuId,
                demande.voyageId(),
                compatible,
                disponibles,
                necessaires,
                manquantes,
                debut,
                fin
        );
    }

    // ==========================================
    // Communication OpenFeign avec Voyages
    // ==========================================

    private List<EtapeDistanteDto> chargerEtapes(
            Long voyageId
    ) {

        try {

            return voyagesClient.listerEtapes(voyageId);

        } catch (NoFallbackAvailableException e) {

            // Exception encapsulée par le Circuit Breaker

            throw traduireExceptionDistante(e);

        } catch (FeignException | CallNotPermittedException e) {

            // Exception directe OpenFeign ou Resilience4j

            throw traduireExceptionDistante(e);
        }
    }

    // ==========================================
    // Gestion des exceptions distantes
    // ==========================================

    private RuntimeException traduireExceptionDistante(
            RuntimeException exception
    ) {

        Throwable cause = exception;

        while (cause != null) {

            // Voyage introuvable

            if (cause instanceof FeignException.NotFound) {

                return new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Voyage introuvable.",
                        exception
                );
            }

            // Service indisponible, timeout
            // ou Circuit Breaker ouvert

            if (cause instanceof RetryableException
                    || cause instanceof FeignException.ServiceUnavailable
                    || cause instanceof CallNotPermittedException
                    || cause instanceof TimeoutException) {

                return new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Le service Voyages est temporairement "
                                + "indisponible. Réessaie plus tard.",
                        exception
                );
            }

            // Autres erreurs HTTP du service distant

            if (cause instanceof FeignException) {

                return new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "La lecture de l'itinéraire a échoué.",
                        exception
                );
            }

            cause = cause.getCause();
        }

        // Conserver les erreurs inattendues pour le diagnostic

        return exception;
    }
}