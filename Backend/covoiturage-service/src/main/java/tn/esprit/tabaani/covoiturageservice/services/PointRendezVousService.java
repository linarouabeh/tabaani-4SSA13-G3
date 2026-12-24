package tn.esprit.tabaani.covoiturageservice.services;

import tn.esprit.tabaani.covoiturageservice.dto.PointRendezVousDto;

import java.util.List;

/**
 * Fonctionnalite F1 : optimisation intelligente des points de rendez-vous.
 * Recommande, pour un trajet existant, les meilleurs lieux de rassemblement
 * situes a proximite d'une position geographique donnee.
 */
public interface PointRendezVousService {

    /**
     * @param trajetId   identifiant du trajet (doit exister)
     * @param latitude   latitude de la position de reference
     * @param longitude  longitude de la position de reference
     * @param rayonKm    rayon de recherche en kilometres (strictement positif)
     * @return les points de rendez-vous tries par distance croissante puis
     *         identifiant ; seul le premier porte recommande = true ;
     *         liste vide si aucun lieu adapte (HTTP 200), jamais de fausses
     *         donnees en cas d'erreur distante (503/502 leves a la place).
     */
    List<PointRendezVousDto> recommander(Long trajetId, double latitude, double longitude, double rayonKm);
}
