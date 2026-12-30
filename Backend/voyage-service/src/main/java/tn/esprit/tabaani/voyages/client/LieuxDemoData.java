package tn.esprit.tabaani.voyages.client;

import tn.esprit.tabaani.voyages.client.dto.CategorieDto;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

/** Lieux de demonstration (vraies coordonnees GPS en Tunisie). */
public final class LieuxDemoData {

    private LieuxDemoData() {}

    public static List<LieuDto> lieux() {
        return List.of(
            lieu(1L,  "Musee du Bardo",             "MUSEE",           "Tunis",      36.8097, 10.1342, "09:00", "17:00", 120, 13),
            lieu(2L,  "Site de Carthage",           "SITE_HISTORIQUE", "Tunis",      36.8528, 10.3233, "08:00", "19:00", 120, 12),
            lieu(3L,  "Sidi Bou Said",              "VILLAGE",         "Tunis",      36.8687, 10.3416, "08:00", "22:00",  90,  0),
            lieu(4L,  "Amphitheatre d'El Jem",      "SITE_HISTORIQUE", "Sahel",      35.2964, 10.7069, "08:00", "19:00",  90, 12),
            lieu(5L,  "Medina de Kairouan",         "MEDINA",          "Centre",     35.6781, 10.0963, "08:00", "18:00", 150,  0),
            lieu(6L,  "Chott el Jerid",             "DESERT",          "Sud",        33.7000,  8.4333, "06:00", "20:00",  60,  0),
            lieu(7L,  "Oasis de Chebika",           "DESERT",          "Sud",        34.3197,  7.9381, "08:00", "18:00",  90,  5),
            lieu(8L,  "Ksar Ouled Soltane",         "SITE_HISTORIQUE", "Sud",        32.7897, 10.5153, "08:00", "18:00",  60,  3),
            lieu(9L,  "Dunes de Douz",              "DESERT",          "Sud",        33.4575,  9.0203, "07:00", "19:00", 180,  0),
            lieu(10L, "Plage de Djerba",            "PLAGE",           "Sud",        33.8578, 10.9839, "08:00", "20:00", 180,  0),
            lieu(11L, "Foret d'Ain Draham",         "MONTAGNE",        "Nord-Ouest", 36.7792,  8.6869, "07:00", "19:00", 180,  0),
            lieu(12L, "Plage de Tabarka",           "PLAGE",           "Nord-Ouest", 36.9544,  8.7581, "08:00", "20:00", 120,  0),
            lieu(13L, "Parc national de l'Ichkeul", "PARC",            "Nord",       37.1636,  9.6746, "08:00", "17:00", 120,  6)
        );
    }

    private static LieuDto lieu(Long id, String nom, String categorie, String region,
                                double lat, double lon, String ouverture, String fermeture,
                                int dureeMin, int prix) {
        LieuDto l = new LieuDto();
        l.setId(id);
        l.setNom(nom);
        l.setDescription(nom + " (" + region + ")");
        l.setAdresse(region + ", Tunisie");
        l.setLatitude(lat);
        l.setLongitude(lon);
        l.setCategorie(new CategorieDto(null, categorie));
        l.setRegion(region);
        l.setHeureOuverture(LocalTime.parse(ouverture));
        l.setHeureFermeture(LocalTime.parse(fermeture));
        l.setDureeVisiteMinutes(dureeMin);
        l.setPrixEntree(BigDecimal.valueOf(prix));
        l.setDemo(true);
        return l;
    }
}