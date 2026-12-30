package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.Test;
import tn.esprit.tabaani.lieux.dto.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OptimiseurTransportPerformanceTest {

    private final OptimiseurTransport optimiseur =
            new OptimiseurTransport();

    @Test
    void doitOptimiserGroupeDe50Avec100Offres() {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        var demande = new OptimisationTransportRequest(
                "Tunis",
                "Tabarka",
                50,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                150,
                new BigDecimal("2000"),
                0,
                PreferenceTransport.ECONOMIQUE,
                true
        );

        List<OptionTransportDto> offres =
                new ArrayList<>();

        for (long id = 1; id <= 100; id++) {

            offres.add(new OptionTransportDto(
                    id,
                    "COVOITURAGE",
                    "Trajet " + id,
                    4,
                    0,
                    BigDecimal.valueOf(10 + id % 10),
                    BigDecimal.ZERO,
                    depart.plusHours(1),
                    depart.plusHours(4)
            ));
        }

        long debut = System.nanoTime();

        var solutions = assertTimeout(
                Duration.ofSeconds(10),
                () -> optimiseur.optimiser(demande, offres)
        );

        long dureeMs =
                (System.nanoTime() - debut) / 1_000_000;

        assertFalse(solutions.isEmpty());

        var meilleure = solutions.get(0);

        assertEquals(50, meilleure.nombrePersonnes());

        assertEquals(
                0,
                new BigDecimal("510")
                        .compareTo(meilleure.coutTotal())
        );

        assertTrue(
                meilleure.coutTotal()
                        .compareTo(demande.budget()) <= 0
        );

        assertEquals(
                50,
                meilleure.options().stream()
                        .mapToInt(
                                OptionTransportDto::personnesAffectees
                        )
                        .sum()
        );

        System.out.println("===== PERFORMANCE F3 =====");
        System.out.println("Nombre de personnes : 50");
        System.out.println("Nombre d'offres : 100");
        System.out.println("Temps : " + dureeMs + " ms");
        System.out.println("Coût : "
                + meilleure.coutTotal() + " DT");
        System.out.println("Nombre de véhicules : "
                + meilleure.nombreVehicules());
        System.out.println("Nombre de solutions : "
                + solutions.size());
    }
}