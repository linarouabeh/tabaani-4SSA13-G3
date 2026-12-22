package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.Test;
import tn.esprit.tabaani.lieux.dto.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OptimiseurTransportTest {

    private final OptimiseurTransport optimiseur =
            new OptimiseurTransport();

    private final LocalDateTime depart =
            LocalDateTime.of(2027, 1, 10, 7, 0);

    private OptimisationTransportRequest creerDemande(
            int personnes,
            int conducteurs,
            String budget,
            PreferenceTransport preference,
            boolean separation
    ) {

        return new OptimisationTransportRequest(
                "Tunis",
                "Tabarka",
                personnes,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                150,
                new BigDecimal(budget),
                conducteurs,
                preference,
                separation
        );
    }

    private List<OptionTransportDto> creerOffres() {

        return List.of(

                new OptionTransportDto(
                        1L,
                        "COVOITURAGE",
                        "Covoiturage A",
                        3,
                        0,
                        new BigDecimal("12.00"),
                        BigDecimal.ZERO,
                        depart.plusHours(1),
                        depart.plusHours(4)
                ),

                new OptionTransportDto(
                        2L,
                        "COVOITURAGE",
                        "Covoiturage B",
                        2,
                        0,
                        new BigDecimal("15.00"),
                        BigDecimal.ZERO,
                        depart.plusHours(1),
                        depart.plusHours(3)
                ),

                new OptionTransportDto(
                        3L,
                        "LOCATION",
                        "Toyota Yaris",
                        5,
                        0,
                        new BigDecimal("90.00"),
                        new BigDecimal("300.00"),
                        depart,
                        depart.plusMinutes(150)
                ),

                new OptionTransportDto(
                        4L,
                        "LOCATION",
                        "Renault 7 places",
                        7,
                        0,
                        new BigDecimal("180.00"),
                        new BigDecimal("500.00"),
                        depart,
                        depart.plusMinutes(150)
                )
        );
    }

    // TEST 1 : meilleure combinaison économique

    @Test
    void doitTrouverSolutionMixteA114DT() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        var meilleure = solutions.get(0);

        assertEquals("MIXTE", meilleure.typeSolution());

        assertEquals(
                0,
                new BigDecimal("114.00")
                        .compareTo(meilleure.coutTotal())
        );

        assertEquals(7, meilleure.nombrePersonnes());
        assertEquals(2, meilleure.nombreVehicules());

        System.out.println(
                "Solution optimale : "
                        + meilleure.coutTotal() + " DT"
        );
    }

    // TEST 2 : budget insuffisant

    @Test
    void doitRefuserBudgetInsuffisant() {

        var demande = creerDemande(
                7, 1, "50",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 3 : groupe qui refuse de se séparer

    @Test
    void doitGarderGroupeEnsemble() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.ECONOMIQUE, false
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        var meilleure = solutions.get(0);

        assertEquals("LOCATION", meilleure.typeSolution());
        assertEquals(1, meilleure.nombreVehicules());

        assertEquals(
                0,
                new BigDecimal("180.00")
                        .compareTo(meilleure.coutTotal())
        );
    }

    // TEST 4 : aucun conducteur disponible

    @Test
    void doitRefuserLocationSansConducteur() {

        var demande = creerDemande(
                7, 0, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 5 : covoiturage uniquement

    @Test
    void doitChoisirCovoiturageEconomique() {

        var demande = creerDemande(
                3, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        var meilleure = solutions.get(0);

        assertEquals(
                "COVOITURAGE",
                meilleure.typeSolution()
        );

        assertEquals(
                0,
                new BigDecimal("36.00")
                        .compareTo(meilleure.coutTotal())
        );
    }

    // TEST 6 : aucune offre disponible

    @Test
    void doitGererAbsenceOffres() {

        var demande = creerDemande(
                4, 1, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, List.of()
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 7 : arrivée trop tardive

    @Test
    void doitIgnorerTrajetEnRetard() {

        var demande = creerDemande(
                2, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var trajetRetard = new OptionTransportDto(
                10L,
                "COVOITURAGE",
                "Trajet en retard",
                4,
                0,
                new BigDecimal("10"),
                BigDecimal.ZERO,
                depart,
                depart.plusHours(8)
        );

        var solutions = optimiseur.optimiser(
                demande, List.of(trajetRetard)
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 8 : caution séparée du prix

    @Test
    void doitSeparerCautionEtCout() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        var meilleure = solutions.get(0);

        assertEquals(
                0,
                new BigDecimal("300.00")
                        .compareTo(meilleure.cautionTotale())
        );

        assertEquals(
                0,
                new BigDecimal("114.00")
                        .compareTo(meilleure.coutTotal())
        );
    }

    // TEST 9 : préférence pour la rapidité

    @Test
    void doitChoisirSolutionLaPlusRapide() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.PLUS_RAPIDE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        var meilleure = solutions.get(0);

        assertEquals(1, meilleure.nombreVehicules());

        assertEquals(
                depart.plusMinutes(150),
                meilleure.heureArrivee()
        );
    }

    // TEST 10 : minimiser le nombre de véhicules

    @Test
    void doitMinimiserNombreVehicules() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.MOINS_DE_VEHICULES, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        var meilleure = solutions.get(0);

        assertEquals(1, meilleure.nombreVehicules());
        assertEquals("LOCATION", meilleure.typeSolution());
    }
}