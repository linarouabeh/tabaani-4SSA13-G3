package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.clients.CovoiturageClient;
import tn.esprit.tabaani.lieux.clients.LocationClient;
import tn.esprit.tabaani.lieux.dto.*;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class OptimisationTransportServiceAvanceTest {

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private CovoiturageClient covoiturageClient;

    @Mock
    private LocationClient locationClient;

    private OptimisationTransportService service;

    private final LocalDateTime depart =
            LocalDateTime.now().plusDays(10);

    @BeforeEach
    void setUp() {

        service = new OptimisationTransportService(
                lieuRepository,
                covoiturageClient,
                locationClient,
                new OptimiseurTransport()
        );
    }

    private void lieuExiste() {

        Lieu lieu = new Lieu();
        lieu.setId(1L);
        lieu.setNom("Plage de Tabarka");

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));
    }

    private OptimisationTransportRequest demande(
            int conducteurs
    ) {

        return new OptimisationTransportRequest(
                "Tunis",
                "Tabarka",
                3,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                150,
                new BigDecimal("200"),
                conducteurs,
                PreferenceTransport.ECONOMIQUE,
                true
        );
    }

    private TrajetDisponibleDto trajet(
            Long id,
            int places,
            String prix
    ) {

        return new TrajetDisponibleDto(
                id,
                "Tunis",
                "Tabarka",
                depart.plusHours(1),
                depart.plusHours(4),
                places,
                new BigDecimal(prix),
                "PROGRAMME"
        );
    }

    private VehiculeDisponibleDto vehicule(
            Long id,
            String marque,
            String modele
    ) {

        return new VehiculeDisponibleDto(
                id,
                marque,
                modele,
                5,
                "Tunis",
                new BigDecimal("90"),
                new BigDecimal("300"),
                "DISPONIBLE"
        );
    }

    private void simulerTrajets(
            List<TrajetDisponibleDto> trajets
    ) {

        when(covoiturageClient.rechercherTrajetsDisponibles(
                anyString(), anyString(), any(), any()
        )).thenReturn(trajets);
    }

    private void simulerVehicules(
            List<VehiculeDisponibleDto> vehicules
    ) {

        when(locationClient.rechercherVehiculesDisponibles(
                anyString(), anyString(), any(), any()
        )).thenReturn(vehicules);
    }

    private void verifierAvertissement(
            OptimisationTransportResponse resultat,
            String texte
    ) {

        assertTrue(resultat.resultatPartiel());

        assertTrue(
                resultat.avertissements().stream()
                        .anyMatch(message ->
                                message.contains(texte))
        );
    }

    // TEST 1 : identifiant du lieu négatif

    @Test
    void doitRefuserLieuIdNegatif() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        -1L, demande(0)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                lieuRepository,
                covoiturageClient,
                locationClient
        );
    }

    // TEST 2 : identifiant du lieu égal à zéro

    @Test
    void doitRefuserLieuIdZero() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        0L, demande(0)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                lieuRepository,
                covoiturageClient,
                locationClient
        );
    }

    // TEST 3 : identifiant du lieu nul

    @Test
    void doitRefuserLieuIdNull() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        null, demande(0)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                lieuRepository,
                covoiturageClient,
                locationClient
        );
    }

    // TEST 4 : trajet avec identifiant négatif

    @Test
    void doitSignalerTrajetIdNegatif() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(-1L, 3, "1"),
                trajet(2L, 3, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );

        assertEquals(
                2L,
                resultat.solutionRecommandee()
                        .options().get(0).offreId()
        );
    }

    // TEST 5 : trajet avec identifiant égal à zéro

    @Test
    void doitSignalerTrajetIdZero() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(0L, 3, "1"),
                trajet(2L, 3, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );
    }

    // TEST 6 : trajet avec identifiant nul

    @Test
    void doitSignalerTrajetIdNull() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(null, 3, "1"),
                trajet(2L, 3, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );
    }

    // TEST 7 : trajet nul dans la liste

    @Test
    void doitSignalerTrajetNull() {

        lieuExiste();

        simulerTrajets(Arrays.asList(
                null,
                trajet(2L, 3, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );
    }

    // TEST 8 : prix négatif

    @Test
    void doitSignalerPrixNegatif() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 3, "-10"),
                trajet(2L, 3, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );

        assertEquals(
                0,
                new BigDecimal("30").compareTo(
                        resultat.solutionRecommandee()
                                .coutTotal()
                )
        );
    }

    // TEST 9 : trajet complet mais valide

    @Test
    void doitIgnorerTrajetCompletSansAvertissement() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 0, "10")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertFalse(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());
    }

    // TEST 10 : tous les trajets sont invalides

    @Test
    void doitRetourner503SiTousTrajetsInvalides() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(-1L, 3, "10"),
                trajet(0L, 3, "10")
        ));

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        1L, demande(0)
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );
    }

    // TEST 11 : véhicule avec marque vide

    @Test
    void doitSignalerMarqueVide() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 3, "10")
        ));

        simulerVehicules(List.of(
                vehicule(10L, " ", "Yaris")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(1)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );

        verify(locationClient, never())
                .obtenirDevis(anyLong(), any(), any());
    }

    // TEST 12 : véhicule avec modèle vide

    @Test
    void doitSignalerModeleVide() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 3, "10")
        ));

        simulerVehicules(List.of(
                vehicule(10L, "Toyota", " ")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(1)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );

        verify(locationClient, never())
                .obtenirDevis(anyLong(), any(), any());
    }

    // TEST 13 : véhicule avec identifiant invalide

    @Test
    void doitSignalerVehiculeIdInvalide() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 3, "10")
        ));

        simulerVehicules(List.of(
                vehicule(-10L, "Toyota", "Yaris")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(1)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "données invalides"
        );

        verify(locationClient, never())
                .obtenirDevis(anyLong(), any(), any());
    }

    // TEST 14 : réponse Location nulle

    @Test
    void doitGererReponseLocationNulle() {

        lieuExiste();

        simulerTrajets(List.of(
                trajet(1L, 3, "10")
        ));

        simulerVehicules(null);

        var resultat = service.optimiserTransport(
                1L, demande(1)
        );

        assertTrue(resultat.solutionTrouvee());

        verifierAvertissement(
                resultat, "Réponse invalide"
        );
    }

    // TEST 15 : covoiturages dupliqués

    @Test
    void doitIgnorerTrajetsDupliques() {

        lieuExiste();

        var trajet = trajet(1L, 2, "10");

        simulerTrajets(List.of(
                trajet,
                trajet,
                trajet
        ));

        var resultat = service.optimiserTransport(
                1L, demande(0)
        );

        assertFalse(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());
    }
}