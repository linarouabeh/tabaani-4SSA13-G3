package tn.esprit.tabaani.voyages.service;

import tn.esprit.tabaani.voyages.client.dto.LieuDto;

/** Calculs geographiques simples. */
public final class GeoUtils {

    /** Vitesse moyenne sur route en Tunisie (km/h). */
    public static final double VITESSE_MOYENNE_KMH = 60.0;

    private GeoUtils() {}

    /** Distance a vol d'oiseau (formule de Haversine), en km. */
    public static double distanceKm(LieuDto a, LieuDto b) {
        if (a == null || b == null || a.getLatitude() == null || b.getLatitude() == null
                || a.getLongitude() == null || b.getLongitude() == null) {
            return 0;
        }
        double r = 6371;
        double dLat = Math.toRadians(b.getLatitude() - a.getLatitude());
        double dLon = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a.getLatitude())) * Math.cos(Math.toRadians(b.getLatitude()))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    /** Temps de trajet en minutes. */
    public static long minutesTrajet(double km) {
        return Math.round(km / VITESSE_MOYENNE_KMH * 60);
    }

    public static double arrondi(double km) {
        return Math.round(km * 10) / 10.0;
    }
}
