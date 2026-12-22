package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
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

    public record Demande(
            @NotBlank String motCle,
            @NotNull @Positive Integer quantite,
            @NotNull LocalDate debut,
            @NotNull LocalDate fin,
            @NotNull @PositiveOrZero BigDecimal budget
    ) {}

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

    public Resultat recommander(Long lieuId, Demande demande) {
        if (demande.fin().isBefore(demande.debut())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La date de fin précède la date de début."
            );
        }

        lieuService.afficherLieuParId(lieuId);

        long jours = ChronoUnit.DAYS.between(demande.debut(), demande.fin()) + 1;
        List<MaterielDisponibleDto> offres = chargerOffres(demande);
        List<MaterielDisponibleDto> articles = new ArrayList<>();
        Set<Long> idsRetenus = new HashSet<>();
        BigDecimal cout = BigDecimal.ZERO;
        BigDecimal caution = BigDecimal.ZERO;

        for (MaterielDisponibleDto offre : offres) {
            if (articles.size() == demande.quantite()) {
                break;
            }
            if (idsRetenus.contains(offre.id())) {
                continue;
            }

            BigDecimal prixSejour = offre.pricePerDay().multiply(BigDecimal.valueOf(jours));
            BigDecimal nouveauTotal = cout.add(prixSejour);
            if (nouveauTotal.compareTo(demande.budget()) > 0) {
                break;
            }

            articles.add(offre);
            idsRetenus.add(offre.id());
            cout = nouveauTotal;
            if (offre.depositAmount() != null) {
                caution = caution.add(offre.depositAmount());
            }
        }

        return new Resultat(
                lieuId, jours, demande.quantite(), articles.size(),
                demande.quantite() - articles.size(), cout, caution, List.copyOf(articles)
        );
    }

    private List<MaterielDisponibleDto> chargerOffres(Demande demande) {
        try {
            List<MaterielDisponibleDto> offres = marketplaceClient.rechercherDisponibles(
                    demande.motCle().trim(), demande.debut(), demande.fin()
            );

            if (offres == null || offres.stream().anyMatch(offre ->
                    offre == null || offre.id() == null || offre.pricePerDay() == null
                            || offre.pricePerDay().signum() < 0
                            || (offre.depositAmount() != null && offre.depositAmount().signum() < 0))) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "Marketplace a renvoyé une offre invalide."
                );
            }

            return offres.stream()
                    .sorted(Comparator.comparing(MaterielDisponibleDto::pricePerDay)
                            .thenComparing(MaterielDisponibleDto::id))
                    .toList();

        } catch (RetryableException | FeignException.ServiceUnavailable e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Service Marketplace indisponible.", e
            );
        } catch (FeignException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Impossible de lire les offres de Marketplace.", e
            );
        }
    }
}