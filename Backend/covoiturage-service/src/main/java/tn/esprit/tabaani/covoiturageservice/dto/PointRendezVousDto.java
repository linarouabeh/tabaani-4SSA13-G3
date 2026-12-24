package tn.esprit.tabaani.covoiturageservice.dto;

/**
 * Point de rendez-vous recommande pour un trajet, calcule par le microservice
 * Covoiturage a partir des lieux distants de Lieux & Decouverte.
 *
 * distanceMetres : distance geodesique (Haversine, rayon terrestre 6371 km)
 * arrondie au metre ; le tri utilise la distance exacte avant arrondi.
 * recommande : vrai uniquement pour le meilleur resultat de la liste.
 */
public record PointRendezVousDto(
        Long lieuId,
        String nom,
        String adresse,
        Double latitude,
        Double longitude,
        String categorie,
        long distanceMetres,
        boolean recommande
) {
}
