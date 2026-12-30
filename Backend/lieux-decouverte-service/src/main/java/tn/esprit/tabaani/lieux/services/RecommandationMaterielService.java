package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.validation.constraints.*;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.clients.MarketplaceClient;
import tn.esprit.tabaani.lieux.dto.MaterielDisponibleDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeoutException;

@Service
public class RecommandationMaterielService {

    private final ILieuService lieuService;
    private final MarketplaceClient marketplaceClient;

    public RecommandationMaterielService(
            ILieuService lieuService,
            MarketplaceClient marketplaceClient
    ) {
        this.lieuService = lieuService;
        this.marketplaceClient = marketplaceClient;
    }

    // ==========================================
    // DTO de la demande
    // ==========================================

    public record Demande(

            @NotBlank
            String motCle,

            @NotNull
            @Positive
            Integer quantite,

            @NotNull
            LocalDate debut,

            @NotNull
            LocalDate fin,

            @NotNull
            @PositiveOrZero
            BigDecimal budget

    ) {}

    // ==========================================
    // DTO du résultat
    // ==========================================

    public record Resultat(

            Long lieuId,
            long nombreJours,
            int quantiteDemandee,
            int quantiteProposee,
            int quantiteManquante,
            BigDecimal coutLocation,
            BigDecimal cautionTotale,
            List<MaterielDisponibleDto> articles

    ) {}

    // ==========================================
    // F2 - Recommandation de matériel
    // ==========================================

    public Resultat recommander(
            Long lieuId,
            Demande demande
    ) {

        // Vérification des dates

        if (demande.fin().isBefore(demande.debut())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La date de fin doit être supérieure "
                            + "ou égale à la date de début."
            );
        }

        // Vérification de l'existence du lieu

        lieuService.afficherLieuParId(lieuId);

        // Calcul du nombre de jours de location

        long nombreJours = ChronoUnit.DAYS.between(
                demande.debut(),
                demande.fin()
        ) + 1;

        // Communication synchrone avec Marketplace

        List<MaterielDisponibleDto> offres =
                chargerOffres(demande);

        // Validation des données distantes

        if (offres == null || offres.stream().anyMatch(offre ->

                offre == null

                        || offre.id() == null

                        || offre.id() <= 0

                        || offre.name() == null

                        || offre.name().isBlank()

                        || offre.pricePerDay() == null

                        || offre.pricePerDay().signum() < 0

                        || (offre.depositAmount() != null
                        && offre.depositAmount().signum() < 0)

        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Marketplace a renvoyé une offre invalide."
            );
        }

        // Tri des articles par prix croissant

        List<MaterielDisponibleDto> offresTriees =
                offres.stream()
                        .sorted(
                                Comparator.comparing(
                                        MaterielDisponibleDto::pricePerDay
                                ).thenComparing(
                                        MaterielDisponibleDto::id
                                )
                        )
                        .toList();

        // Initialisation du résultat

        List<MaterielDisponibleDto> articles =
                new ArrayList<>();

        Set<Long> identifiantsUtilises =
                new HashSet<>();

        BigDecimal coutLocation = BigDecimal.ZERO;

        BigDecimal cautionTotale = BigDecimal.ZERO;

        // Sélection des articles les moins chers

        for (MaterielDisponibleDto offre : offresTriees) {

            // Quantité demandée atteinte

            if (articles.size() >= demande.quantite()) {
                break;
            }

            // Élimination des doublons

            if (identifiantsUtilises.contains(offre.id())) {
                continue;
            }

            // Calcul du coût pour toute la durée

            BigDecimal coutArticle =
                    offre.pricePerDay().multiply(
                            BigDecimal.valueOf(nombreJours)
                    );

            BigDecimal nouveauCout =
                    coutLocation.add(coutArticle);

            // Vérification du budget

            if (nouveauCout.compareTo(demande.budget()) > 0) {
                break;
            }

            // Ajout de l'article sélectionné

            articles.add(offre);

            identifiantsUtilises.add(offre.id());

            coutLocation = nouveauCout;

            // Calcul séparé de la caution

            BigDecimal cautionArticle =
                    offre.depositAmount() == null
                            ? BigDecimal.ZERO
                            : offre.depositAmount();

            cautionTotale =
                    cautionTotale.add(cautionArticle);
        }

        // Calcul des quantités

        int quantiteProposee = articles.size();

        int quantiteManquante =
                demande.quantite() - quantiteProposee;

        // Construction du résultat

        return new Resultat(

                lieuId,
                nombreJours,
                demande.quantite(),
                quantiteProposee,
                quantiteManquante,
                coutLocation,
                cautionTotale,
                List.copyOf(articles)

        );
    }

    // ==========================================
    // Communication OpenFeign avec Marketplace
    // ==========================================

    private List<MaterielDisponibleDto> chargerOffres(
            Demande demande
    ) {

        try {

            return marketplaceClient.rechercherDisponibles(
                    demande.motCle().trim(),
                    demande.debut(),
                    demande.fin()
            );

        } catch (NoFallbackAvailableException e) {

            throw traduireExceptionDistante(e);

        } catch (FeignException | CallNotPermittedException e) {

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

            // Service indisponible, timeout
            // ou Circuit Breaker ouvert

            if (cause instanceof RetryableException

                    || cause instanceof FeignException.ServiceUnavailable

                    || cause instanceof CallNotPermittedException

                    || cause instanceof TimeoutException) {

                return new ResponseStatusException(

                        HttpStatus.SERVICE_UNAVAILABLE,

                        "Le service Marketplace est temporairement "
                                + "indisponible. Réessaie plus tard.",

                        exception
                );
            }

            // Autres erreurs HTTP distantes

            if (cause instanceof FeignException) {

                return new ResponseStatusException(

                        HttpStatus.BAD_GATEWAY,

                        "La récupération des offres Marketplace "
                                + "a échoué.",

                        exception
                );
            }

            cause = cause.getCause();
        }

        // Conservation des erreurs inattendues

        return exception;
    }
}