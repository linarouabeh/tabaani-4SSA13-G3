package tn.esprit.tabaani.covoiturageservice.services.impl;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.clients.LieuClient;
import tn.esprit.tabaani.covoiturageservice.dto.LieuDto;
import tn.esprit.tabaani.covoiturageservice.dto.PointRendezVousDto;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;
import tn.esprit.tabaani.covoiturageservice.services.PointRendezVousService;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class PointRendezVousServiceImpl
        implements PointRendezVousService {

    private static final double RAYON_TERRESTRE_KM = 6371.0;

    private final LieuClient lieuClient;
    private final TrajetRepository trajetRepository;
    private final Set<String> categoriesAutorisees;

    public PointRendezVousServiceImpl(
            LieuClient lieuClient,
            TrajetRepository trajetRepository,
            @Value("${tabaani.rdv.categories-autorisees:PARKING,PLACE_PUBLIQUE,STATION_SERVICE}")
            String categoriesCsv
    ) {
        this.lieuClient = lieuClient;
        this.trajetRepository = trajetRepository;

        Set<String> categories = new HashSet<>();

        for (String categorie : categoriesCsv.split(",")) {

            String normalisee = categorie.trim()
                    .toUpperCase(Locale.ROOT);

            if (!normalisee.isEmpty()) {
                categories.add(normalisee);
            }
        }

        this.categoriesAutorisees = categories;
    }

    @Override
    public List<PointRendezVousDto> recommander(
            Long trajetId,
            double latitude,
            double longitude,
            double rayonKm
    ) {

        // 1. Validation des paramètres
        validerParametres(latitude, longitude, rayonKm);

        // 2. Vérification de l'existence du trajet
        trajetRepository.findById(trajetId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Trajet introuvable"
                ));

        // 3. Communication synchrone OpenFeign
        List<LieuDto> lieux = chargerLieux();

        // 4. Sélection des lieux compatibles
        record Candidat(LieuDto lieu, double distanceKm) {}

        List<Candidat> candidats = new ArrayList<>();

        for (LieuDto lieu : lieux) {

            if (lieu == null
                    || lieu.id() == null
                    || !coordonneesValides(
                    lieu.latitude(),
                    lieu.longitude()
            )) {
                continue;
            }

            // Extraction du nom de la catégorie distante
            String categorie = extraireNomCategorie(lieu);

            // Filtrage des catégories autorisées
            if (!categorieAutorisee(categorie)) {
                continue;
            }

            // Calcul de la distance avec Haversine
            double distance = distanceHaversineKm(
                    latitude,
                    longitude,
                    lieu.latitude(),
                    lieu.longitude()
            );

            // Filtrage selon le rayon demandé
            if (distance <= rayonKm) {
                candidats.add(new Candidat(lieu, distance));
            }
        }

        // A distance egale, preferer un parking ou une place a une station.
        candidats.sort(
                Comparator.comparingDouble(Candidat::distanceKm)
                        .thenComparing(c -> "STATION_SERVICE".equalsIgnoreCase(extraireNomCategorie(c.lieu()).trim()))
                        .thenComparingLong(c -> c.lieu().id())
        );

        // 6. Construction des DTO de réponse
        List<PointRendezVousDto> resultats = new ArrayList<>();

        for (Candidat candidat : candidats) {

            LieuDto lieu = candidat.lieu();

            resultats.add(new PointRendezVousDto(
                    lieu.id(),
                    lieu.nom(),
                    lieu.adresse(),
                    lieu.latitude(),
                    lieu.longitude(),
                    extraireNomCategorie(lieu),
                    Math.round(candidat.distanceKm() * 1000.0),
                    false
            ));
        }

        // 7. Recommandation du lieu le plus proche
        if (!resultats.isEmpty()) {

            PointRendezVousDto premier = resultats.get(0);

            resultats.set(0, new PointRendezVousDto(
                    premier.lieuId(),
                    premier.nom(),
                    premier.adresse(),
                    premier.latitude(),
                    premier.longitude(),
                    premier.categorie(),
                    premier.distanceMetres(),
                    true
            ));
        }

        return resultats;
    }

    // Validation des paramètres de recherche
    private void validerParametres(
            double latitude,
            double longitude,
            double rayonKm
    ) {

        if (!Double.isFinite(latitude)
                || latitude < -90.0
                || latitude > 90.0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Latitude invalide : elle doit etre comprise entre -90 et 90"
            );
        }

        if (!Double.isFinite(longitude)
                || longitude < -180.0
                || longitude > 180.0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Longitude invalide : elle doit etre comprise entre -180 et 180"
            );
        }

        if (!Double.isFinite(rayonKm) || rayonKm <= 0.0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Le rayon doit etre strictement positif"
            );
        }
    }

    // Appel du microservice Lieux-découverte via OpenFeign
    private List<LieuDto> chargerLieux() {

        try {

            List<LieuDto> lieux = lieuClient.lister();

            if (lieux == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Reponse vide ou incompatible du microservice Lieux & Decouverte"
                );
            }

            return lieux;

        } catch (RetryableException |
                 FeignException.ServiceUnavailable erreur) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Microservice Lieux & Decouverte indisponible",
                    erreur
            );

        } catch (DecodeException erreur) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Reponse incompatible du microservice Lieux & Decouverte",
                    erreur
            );

        } catch (FeignException erreur) {
            if (erreur.status() == 401 || erreur.status() == 403) {
                throw new ResponseStatusException(HttpStatus.valueOf(erreur.status()),
                        "Acces refuse par le service Lieux");
            }

            boolean indisponible =
                    erreur.status() == 503
                            || aPourCause(erreur, ConnectException.class)
                            || aPourCause(erreur, SocketTimeoutException.class);

            if (indisponible) {

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Microservice Lieux & Decouverte indisponible",
                        erreur
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Erreur de communication avec Lieux & Decouverte",
                    erreur
            );
        }
    }

    // Vérification des causes d'une erreur Feign
    private boolean aPourCause(
            Throwable erreur,
            Class<? extends Throwable> type
    ) {

        Throwable cause = erreur.getCause();

        while (cause != null) {

            if (type.isInstance(cause)) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    // Validation des coordonnées géographiques
    private boolean coordonneesValides(
            Double latitude,
            Double longitude
    ) {

        return latitude != null
                && longitude != null
                && Double.isFinite(latitude)
                && Double.isFinite(longitude)
                && latitude >= -90.0
                && latitude <= 90.0
                && longitude >= -180.0
                && longitude <= 180.0;
    }

    // Extraction du nom de la catégorie JSON distante
    private String extraireNomCategorie(LieuDto lieu) {

        if (lieu == null || lieu.categorie() == null) {
            return null;
        }

        return lieu.categorie().nom();
    }

    // Vérification des catégories autorisées
    private boolean categorieAutorisee(String categorie) {

        return categorie != null
                && categoriesAutorisees.contains(
                categorie.trim().toUpperCase(Locale.ROOT)
        );
    }

    // Calcul de la distance géographique avec Haversine
    private double distanceHaversineKm(
            double lat1,
            double lon1,
            double lat2,
            double lon2
    ) {

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a =
                Math.sin(dLat / 2.0)
                        * Math.sin(dLat / 2.0)
                        + Math.cos(Math.toRadians(lat1))
                        * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLon / 2.0)
                        * Math.sin(dLon / 2.0);

        return 2.0 * RAYON_TERRESTRE_KM
                * Math.asin(
                Math.min(1.0, Math.sqrt(a))
        );
    }
}
