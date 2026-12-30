package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.esprit.tabaani.lieux.clients.CovoiturageClient;
import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.*;
import tn.esprit.tabaani.lieux.entities.*;
import tn.esprit.tabaani.lieux.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RemplacementLieuPerformanceTest {

    @Mock
    private ILieuService lieuService;

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private FermetureLieuRepository fermetureLieuRepository;

    @Mock
    private VoyagesClient voyagesClient;

    @Mock
    private CovoiturageClient covoiturageClient;

    @InjectMocks
    private RemplacementLieuService service;

    @Test
    void centLieuxCentTrajets_performanceEtCache() {

        LocalDateTime debut =
                LocalDateTime.of(2027, 3, 10, 9, 0);

        LocalDateTime fin = debut.plusHours(8);

        Categorie categorie = new Categorie();
        categorie.setId(1L);
        categorie.setNom("Nature");

        Lieu lieuInitial = new Lieu();

        lieuInitial.setId(1L);
        lieuInitial.setNom("Lieu initial");
        lieuInitial.setAdresse("Tunis");
        lieuInitial.setLatitude(36.80);
        lieuInitial.setLongitude(10.18);
        lieuInitial.setCategorie(categorie);

        when(lieuService.afficherLieuParId(1L))
                .thenReturn(lieuInitial);

        // 1. Simuler les étapes du voyage.

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(List.of(
                        new EtapeDistanteDto(
                                10L, 1,
                                debut.minusHours(1),
                                debut,
                                200L
                        ),
                        new EtapeDistanteDto(
                                11L, 2,
                                debut.plusHours(1),
                                debut.plusHours(2),
                                1L
                        ),
                        new EtapeDistanteDto(
                                12L, 3,
                                fin,
                                fin.plusHours(1),
                                201L
                        )
                ));

        // 2. Simuler la fermeture du lieu initial.

        when(fermetureLieuRepository.compterFermetures(
                1L,
                debut.plusHours(1),
                debut.plusHours(2)
        )).thenAnswer(invocation -> {

            Class<?> type =
                    invocation.getMethod().getReturnType();

            if (type == int.class || type == Integer.class) {
                return 1;
            }

            return 1L;
        });

        // 3. Générer 100 lieux candidats.

        List<Lieu> candidats = new ArrayList<>();

        List<RemplacementLieuRequest.AccesLieu> acces =
                new ArrayList<>();

        for (long i = 2; i <= 101; i++) {

            Lieu lieu = new Lieu();

            lieu.setId(i);
            lieu.setNom("Lieu alternatif " + i);
            lieu.setAdresse("Ariana");
            lieu.setLatitude(36.85 + i * 0.0001);
            lieu.setLongitude(10.19);
            lieu.setCategorie(categorie);

            candidats.add(lieu);

            acces.add(
                    new RemplacementLieuRequest.AccesLieu(
                            i,
                            "Ariana",
                            10,
                            20
                    )
            );

            when(fermetureLieuRepository
                    .findByLieuIdOrderByDateDebutAsc(i))
                    .thenReturn(List.of());
        }

        when(lieuRepository.findByCategorie_IdAndIdNot(
                1L, 1L
        )).thenReturn(candidats);

        // 4. Générer 100 trajets disponibles.

        List<TrajetDisponibleDto> trajets =
                new ArrayList<>();

        for (long i = 1; i <= 100; i++) {

            trajets.add(
                    new TrajetDisponibleDto(
                            i,
                            "Tunis",
                            "Ariana",
                            debut.plusMinutes(15),
                            debut.plusMinutes(60 + i),
                            5,
                            BigDecimal.valueOf(10 + i % 20),
                            "PROGRAMME"
                    )
            );
        }

        when(covoiturageClient
                .rechercherTrajetsDisponibles(
                        "Tunis",
                        "Ariana",
                        debut,
                        fin
                ))
                .thenReturn(trajets);

        // 5. Construire la demande.

        RemplacementLieuRequest demande =
                new RemplacementLieuRequest(
                        100L,
                        10L,
                        11L,
                        12L,
                        "Tunis",
                        3,
                        60,
                        new BigDecimal("100"),
                        acces
                );

        // 6. Mesurer le temps d'exécution.

        long debutExecution = System.nanoTime();

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(
                        1L,
                        demande
                );

        long tempsMs =
                (System.nanoTime() - debutExecution)
                        / 1_000_000;

        // 7. Afficher les résultats.

        System.out.println(
                "\n========== PERFORMANCE F4 =========="
        );

        System.out.println(
                "Nombre de lieux : " + candidats.size()
        );

        System.out.println(
                "Nombre de trajets : " + trajets.size()
        );

        System.out.println(
                "Combinaisons potentielles : "
                        + candidats.size() * trajets.size()
        );

        System.out.println(
                "Alternatives trouvees : "
                        + resultat.nombreAlternatives()
        );

        System.out.println(
                "Meilleur lieu : "
                        + resultat.meilleureAlternative().nomLieu()
        );

        System.out.println(
                "Meilleur trajet : "
                        + resultat.meilleureAlternative().trajetId()
        );

        System.out.println(
                "Temps execution : " + tempsMs + " ms"
        );

        System.out.println(
                "====================================\n"
        );

        // 8. Vérifier les résultats métier.

        assertTrue(resultat.lieuFerme());

        assertTrue(resultat.remplacementTrouve());

        assertEquals(
                100,
                resultat.nombreAlternatives()
        );

        assertNotNull(resultat.meilleureAlternative());

        assertEquals(
                1L,
                resultat.meilleureAlternative().trajetId()
        );

        assertEquals(
                2L,
                resultat.meilleureAlternative().lieuId()
        );

        assertEquals(
                0,
                new BigDecimal("33").compareTo(
                        resultat.meilleureAlternative()
                                .coutTotalTransport()
                )
        );

        // 9. Vérifier le cache OpenFeign.

        verify(voyagesClient, times(1))
                .listerEtapes(100L);

        verify(covoiturageClient, times(1))
                .rechercherTrajetsDisponibles(
                        "Tunis",
                        "Ariana",
                        debut,
                        fin
                );

        // 10. Vérifier la performance.

        assertTrue(
                tempsMs < 5000,
                "Execution trop lente : " + tempsMs + " ms"
        );
    }
}