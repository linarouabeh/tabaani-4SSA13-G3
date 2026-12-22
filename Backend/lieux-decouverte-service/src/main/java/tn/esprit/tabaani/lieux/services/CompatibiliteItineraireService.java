package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.EtapeDistanteDto;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class CompatibiliteItineraireService {

    private final ILieuService lieuService;
    private final VoyagesClient voyagesClient;

    public CompatibiliteItineraireService(
            ILieuService lieuService, VoyagesClient voyagesClient
    ) {
        this.lieuService = lieuService;
        this.voyagesClient = voyagesClient;
    }

    public record Demande(
            @NotNull @Positive Long voyageId,
            @NotNull @Positive Long etapePrecedenteId,
            @NotNull @Positive Long etapeSuivanteId,
            @NotNull @Positive Integer dureeVisiteMinutes,
            @NotNull @PositiveOrZero Integer trajetVersLieuMinutes,
            @NotNull @PositiveOrZero Integer trajetVersEtapeSuivanteMinutes
    ) {}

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

    public Resultat verifier(Long lieuId, Demande demande) {
        lieuService.afficherLieuParId(lieuId);

        List<EtapeDistanteDto> etapes = chargerEtapes(demande.voyageId());
        int index = 0;
        while (index < etapes.size()
                && !demande.etapePrecedenteId().equals(etapes.get(index).id())) {
            index++;
        }

        // Voyages renvoie déjà les étapes dans l'ordre de l'itinéraire.
        if (index + 1 >= etapes.size()
                || !demande.etapeSuivanteId().equals(etapes.get(index + 1).id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Sélectionne deux étapes consécutives du même voyage, dans l'ordre.");
        }

        LocalDateTime depart = etapes.get(index).dateDepart();
        LocalDateTime arrivee = etapes.get(index + 1).dateArrivee();

        if (depart == null || arrivee == null || arrivee.isBefore(depart)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Les horaires des étapes sont incomplets ou incohérents.");
        }

        long disponibles = Duration.between(depart, arrivee).toMinutes();
        long necessaires = (long) demande.trajetVersLieuMinutes()
                + demande.dureeVisiteMinutes()
                + demande.trajetVersEtapeSuivanteMinutes();

        long manquantes = Math.max(0, necessaires - disponibles);
        boolean compatible = manquantes == 0;
        LocalDateTime debut = compatible
                ? depart.plusMinutes(demande.trajetVersLieuMinutes())
                : null;
        LocalDateTime fin = compatible
                ? debut.plusMinutes(demande.dureeVisiteMinutes())
                : null;

        return new Resultat(lieuId, demande.voyageId(), compatible,
                disponibles, necessaires, manquantes, debut, fin);
    }

    private List<EtapeDistanteDto> chargerEtapes(Long voyageId) {
        try {
            return voyagesClient.listerEtapes(voyageId);
        } catch (FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Voyage introuvable.", e);
        } catch (RetryableException | FeignException.ServiceUnavailable e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service Voyages est indisponible.", e);
        } catch (FeignException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "La lecture de l'itinéraire a échoué.", e);
        }
    }
}