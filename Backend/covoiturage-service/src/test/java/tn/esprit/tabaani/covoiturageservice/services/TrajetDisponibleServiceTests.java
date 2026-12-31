package tn.esprit.tabaani.covoiturageservice.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetDisponibleDto;
import tn.esprit.tabaani.covoiturageservice.entities.Conducteur;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.ConducteurRepository;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de la recherche de trajets disponibles (F3) sur H2 en memoire :
 * trajet disponible, trajet annule, trajet complet, trajet arrivant trop
 * tard, arrivee inconnue, tri par prix puis heure d'arrivee, recherche sans
 * resultat et parametres invalides.
 */
@SpringBootTest
@Transactional
class TrajetDisponibleServiceTests {

    private static final LocalDateTime DEPART_MIN = LocalDateTime.of(2027, 1, 10, 7, 0);
    private static final LocalDateTime ARRIVEE_MAX = LocalDateTime.of(2027, 1, 10, 12, 0);

    @Autowired
    private TrajetService trajetService;

    @Autowired
    private TrajetRepository trajetRepository;

    @Autowired
    private ConducteurRepository conducteurRepository;

    private Conducteur conducteur;

    @BeforeEach
    void preparer() {
        conducteur = new Conducteur();
        conducteur.setUtilisateurId(4200L);
        conducteur.setNumeroPermis("TN-F3-" + System.nanoTime());
        conducteur.setVerifie(true);
        conducteur = conducteurRepository.save(conducteur);
    }

    private Trajet creerTrajet(String depart, String destination, LocalDateTime dateDepart,
                               LocalDateTime arrivee, int places, String prix, StatutTrajet statut) {
        Trajet t = new Trajet(conducteur, depart, destination, dateDepart, arrivee, places,
                new BigDecimal(prix), statut);
        return trajetRepository.save(t);
    }

    @Test
    void trajetDisponibleEstRetourneAvecLeContratExact() {
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 10, 30),
                3, "12.00", StatutTrajet.PROGRAMME);

        List<TrajetDisponibleDto> resultats = trajetService.rechercherDisponibles(
                "Tunis", "Tabarka", DEPART_MIN, ARRIVEE_MAX);

        assertEquals(1, resultats.size());
        TrajetDisponibleDto dto = resultats.get(0);
        assertEquals("Tunis", dto.depart());
        assertEquals("Tabarka", dto.destination());
        assertEquals(LocalDateTime.of(2027, 1, 10, 8, 0), dto.dateDepart());
        assertEquals(LocalDateTime.of(2027, 1, 10, 10, 30), dto.dateArriveeEstimee());
        assertEquals(3, dto.placesDisponibles());
        assertEquals(0, new BigDecimal("12.00").compareTo(dto.prixParPlace()));
        assertEquals(StatutTrajet.PROGRAMME, dto.statut());
    }

    @Test
    void trajetsAnnuleCompletOuTropTardSontExclus() {
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 10, 30),
                3, "12.00", StatutTrajet.ANNULE);                                  // annule
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 10, 30),
                0, "12.00", StatutTrajet.COMPLET);                                  // complet
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 11, 0),
                LocalDateTime.of(2027, 1, 10, 13, 0),
                2, "10.00", StatutTrajet.PROGRAMME);                                // arrivee trop tard
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                null,
                2, "10.00", StatutTrajet.PROGRAMME);                                // arrivee inconnue

        List<TrajetDisponibleDto> resultats = trajetService.rechercherDisponibles(
                "Tunis", "Tabarka", DEPART_MIN, ARRIVEE_MAX);

        assertTrue(resultats.isEmpty());
    }

    @Test
    void resultatsTriesParPrixPuisParHeureDArrivee() {
        creerTrajet(" Tunis ", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 30),
                LocalDateTime.of(2027, 1, 10, 10, 30),
                2, "20.00", StatutTrajet.PROGRAMME);                                // casse/espaces tolerees
        creerTrajet("Tunis", "TABARKA",
                LocalDateTime.of(2027, 1, 10, 9, 0),
                LocalDateTime.of(2027, 1, 10, 11, 0),
                1, "12.00", StatutTrajet.PROGRAMME);
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 9, 30),
                4, "12.00", StatutTrajet.PROGRAMME);

        List<TrajetDisponibleDto> resultats = trajetService.rechercherDisponibles(
                "tunis", " tabarka ", DEPART_MIN, ARRIVEE_MAX);

        assertEquals(3, resultats.size());
        assertEquals(0, new BigDecimal("12.00").compareTo(resultats.get(0).prixParPlace()));
        assertEquals(LocalDateTime.of(2027, 1, 10, 9, 30), resultats.get(0).dateArriveeEstimee());
        assertEquals(0, new BigDecimal("12.00").compareTo(resultats.get(1).prixParPlace()));
        assertEquals(LocalDateTime.of(2027, 1, 10, 11, 0), resultats.get(1).dateArriveeEstimee());
        assertEquals(0, new BigDecimal("20.00").compareTo(resultats.get(2).prixParPlace()));
    }

    @Test
    void rechercheSansResultatRetourneUneListeVide() {
        creerTrajet("Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 10, 30),
                3, "12.00", StatutTrajet.PROGRAMME);

        List<TrajetDisponibleDto> resultats = trajetService.rechercherDisponibles(
                "Sfax", "Djerba", DEPART_MIN, ARRIVEE_MAX);

        assertTrue(resultats.isEmpty());
    }

    @Test
    void parametresInvalidesRenvoient400() {
        ResponseStatusException villesManquantes = assertThrows(ResponseStatusException.class,
                () -> trajetService.rechercherDisponibles("  ", "Tabarka", DEPART_MIN, ARRIVEE_MAX));
        assertEquals(400, villesManquantes.getStatusCode().value());

        ResponseStatusException creneauIncoherent = assertThrows(ResponseStatusException.class,
                () -> trajetService.rechercherDisponibles("Tunis", "Tabarka", ARRIVEE_MAX, DEPART_MIN));
        assertEquals(400, creneauIncoherent.getStatusCode().value());
    }

    @Test
    void arriveeEstimeeIncoherenteEstRefuseeALaCreation() {
        Trajet invalide = new Trajet(conducteur, "Tunis", "Tabarka",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 7, 0),                                // avant le depart
                3, new BigDecimal("12.00"), StatutTrajet.PROGRAMME);

        ResponseStatusException refuse = assertThrows(ResponseStatusException.class,
                () -> trajetService.ajouter(invalide));
        assertEquals(400, refuse.getStatusCode().value());
    }
}
