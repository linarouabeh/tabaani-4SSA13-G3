package tn.esprit.tabaani.covoiturageservice.dto;

import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Contrat de reponse de l'endpoint GET /api/trajets/disponibles.
 *
 * Les noms et types des champs sont imposes et doivent rester strictement
 * identiques pour le microservice Lieux & Decouverte (consommateur F3) :
 * id, depart, destination, dateDepart, dateArriveeEstimee, placesDisponibles,
 * prixParPlace, statut. Les entites JPA ne sont jamais retournees telles
 * quelles par cet endpoint.
 */
public record TrajetDisponibleDto(
        Long id,
        String depart,
        String destination,
        LocalDateTime dateDepart,
        LocalDateTime dateArriveeEstimee,
        Integer placesDisponibles,
        BigDecimal prixParPlace,
        StatutTrajet statut
) {
}
