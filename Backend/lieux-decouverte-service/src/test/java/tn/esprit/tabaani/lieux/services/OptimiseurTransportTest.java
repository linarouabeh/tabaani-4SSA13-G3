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
    // TEST 11 : préférence GROUPE_ENSEMBLE
    @Test
    void doitPrivilegierGroupeEnsemble() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.GROUPE_ENSEMBLE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());
        assertEquals(1, solutions.get(0).nombreVehicules());
        assertEquals("LOCATION", solutions.get(0).typeSolution());
    }

    // TEST 12 : combinaison de plusieurs covoiturages
    @Test
    void doitCombinerPlusieursCovoiturages() {

        var demande = creerDemande(
                5, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        var meilleure = solutions.get(0);

        assertEquals("COVOITURAGE", meilleure.typeSolution());
        assertEquals(2, meilleure.nombreVehicules());
        assertEquals(5, meilleure.nombrePersonnes());

        assertEquals(0, new BigDecimal("66")
                .compareTo(meilleure.coutTotal()));
    }

    // TEST 13 : élimination des doublons
    @Test
    void doitIgnorerOffresDupliquees() {

        var demande = creerDemande(
                6, 0, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offre = creerOffres().get(0);

        var solutions = optimiseur.optimiser(
                demande, List.of(offre, offre)
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 14 : prix négatif
    @Test
    void doitIgnorerPrixNegatif() {

        var demande = creerDemande(
                2, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offre = new OptionTransportDto(
                20L, "COVOITURAGE", "Offre invalide",
                4, 0,
                new BigDecimal("-10"),
                BigDecimal.ZERO,
                depart,
                depart.plusHours(2)
        );

        assertTrue(optimiseur.optimiser(
                demande, List.of(offre)
        ).isEmpty());
    }

    // TEST 15 : capacité invalide
    @Test
    void doitIgnorerCapaciteInvalide() {

        var demande = creerDemande(
                2, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offre = new OptionTransportDto(
                21L, "COVOITURAGE", "Capacité invalide",
                0, 0,
                new BigDecimal("10"),
                BigDecimal.ZERO,
                depart,
                depart.plusHours(2)
        );

        assertTrue(optimiseur.optimiser(
                demande, List.of(offre)
        ).isEmpty());
    }

    // TEST 16 : départ trop tôt
    @Test
    void doitIgnorerDepartTropTot() {

        var demande = creerDemande(
                2, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offre = new OptionTransportDto(
                22L, "COVOITURAGE", "Départ trop tôt",
                4, 0,
                new BigDecimal("10"),
                BigDecimal.ZERO,
                depart.minusHours(1),
                depart.plusHours(2)
        );

        assertTrue(optimiseur.optimiser(
                demande, List.of(offre)
        ).isEmpty());
    }

    // TEST 17 : horaires incohérents
    @Test
    void doitIgnorerHorairesIncoherents() {

        var demande = creerDemande(
                2, 0, "100",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offre = new OptionTransportDto(
                23L, "COVOITURAGE", "Horaires invalides",
                4, 0,
                new BigDecimal("10"),
                BigDecimal.ZERO,
                depart.plusHours(2),
                depart.plusHours(1)
        );

        assertTrue(optimiseur.optimiser(
                demande, List.of(offre)
        ).isEmpty());
    }

    // TEST 18 : budget exactement suffisant
    @Test
    void doitAccepterBudgetExact() {

        var demande = creerDemande(
                7, 1, "114",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        assertEquals(0, new BigDecimal("114")
                .compareTo(solutions.get(0).coutTotal()));
    }

    // TEST 19 : nombre maximal de conducteurs
    @Test
    void doitRespecterNombreMaximalConducteurs() {

        var demande = creerDemande(
                10, 1, "500",
                PreferenceTransport.ECONOMIQUE, true
        );

        var offres = List.of(
                creerOffres().get(2),
                creerOffres().get(3)
        );

        var solutions = optimiseur.optimiser(
                demande, offres
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 20 : coût par personne
    @Test
    void doitCalculerCoutParPersonne() {

        var demande = creerDemande(
                7, 1, "200",
                PreferenceTransport.ECONOMIQUE, true
        );

        var solutions = optimiseur.optimiser(
                demande, creerOffres()
        );

        assertFalse(solutions.isEmpty());

        assertEquals(0, new BigDecimal("16.29")
                .compareTo(
                        solutions.get(0).coutParPersonne()
                ));
    }
}