package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.Test;
import tn.esprit.tabaani.lieux.dto.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OptimiseurTransportAvanceTest {

    private final OptimiseurTransport optimiseur =
            new OptimiseurTransport();

    private final LocalDateTime depart =
            LocalDateTime.now().plusDays(10);

    private OptimisationTransportRequest demande() {

        return new OptimisationTransportRequest(
                "Tunis",
                "Tabarka",
                3,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                150,
                new BigDecimal("200"),
                0,
                PreferenceTransport.ECONOMIQUE,
                false
        );
    }

    private OptionTransportDto offre(
            Long id,
            String description,
            String prix
    ) {

        return new OptionTransportDto(
                id,
                "COVOITURAGE",
                description,
                3,
                0,
                new BigDecimal(prix),
                BigDecimal.ZERO,
                depart.plusHours(1),
                depart.plusHours(4)
        );
    }

    // TEST 1 : conservation des quatre meilleures solutions

    @Test
    void doitConserverQuatreMeilleuresCombinaisons() {

        var offres = List.of(
                offre(1L, "Trajet A", "10"),
                offre(2L, "Trajet B", "12"),
                offre(3L, "Trajet C", "14"),
                offre(4L, "Trajet D", "16"),
                offre(5L, "Trajet E", "18")
        );

        var solutions = optimiseur.optimiser(
                demande(), offres
        );

        assertEquals(4, solutions.size());

        assertEquals(0, new BigDecimal("30")
                .compareTo(solutions.get(0).coutTotal()));

        assertEquals(0, new BigDecimal("36")
                .compareTo(solutions.get(1).coutTotal()));

        assertEquals(0, new BigDecimal("42")
                .compareTo(solutions.get(2).coutTotal()));

        assertEquals(0, new BigDecimal("48")
                .compareTo(solutions.get(3).coutTotal()));
    }

    // TEST 2 : classement déterministe

    @Test
    void doitGarantirClassementDeterministe() {

        var offres = List.of(
                offre(1L, "Trajet A", "10"),
                offre(2L, "Trajet B", "10"),
                offre(3L, "Trajet C", "10")
        );

        var offresInversees = new ArrayList<>(offres);

        Collections.reverse(offresInversees);

        var premierResultat = optimiseur.optimiser(
                demande(), offres
        );

        var secondResultat = optimiseur.optimiser(
                demande(), offresInversees
        );

        assertEquals(premierResultat, secondResultat);

        assertEquals(
                1L,
                premierResultat.get(0)
                        .options().get(0).offreId()
        );
    }

    // TEST 3 : identifiant négatif

    @Test
    void doitIgnorerIdentifiantNegatif() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(offre(-1L, "Trajet invalide", "10"))
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 4 : identifiant égal à zéro

    @Test
    void doitIgnorerIdentifiantZero() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(offre(0L, "Trajet invalide", "10"))
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 5 : identifiant nul

    @Test
    void doitIgnorerIdentifiantNull() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(offre(null, "Trajet invalide", "10"))
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 6 : description vide

    @Test
    void doitIgnorerDescriptionVide() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(offre(1L, "   ", "10"))
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 7 : description nulle

    @Test
    void doitIgnorerDescriptionNull() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(offre(1L, null, "10"))
        );

        assertTrue(solutions.isEmpty());
    }

    // TEST 8 : absence d'alternatives dupliquées

    @Test
    void doitEviterAlternativesDupliquees() {

        var trajet = offre(1L, "Trajet A", "10");

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(trajet, trajet, trajet)
        );

        assertEquals(1, solutions.size());
    }

    // TEST 9 : offre invalide parmi des offres valides

    @Test
    void doitConserverOffresValides() {

        var solutions = optimiseur.optimiser(
                demande(),
                List.of(
                        offre(-1L, "Trajet invalide", "1"),
                        offre(2L, "Trajet valide", "10")
                )
        );

        assertEquals(1, solutions.size());

        assertEquals(
                2L,
                solutions.get(0)
                        .options().get(0).offreId()
        );
    }

    // TEST 10 : offre nulle dans la liste

    @Test
    void doitIgnorerOffreNull() {

        List<OptionTransportDto> offres =
                new ArrayList<>();

        offres.add(null);
        offres.add(offre(1L, "Trajet valide", "10"));

        var solutions = optimiseur.optimiser(
                demande(), offres
        );

        assertEquals(1, solutions.size());
    }
}