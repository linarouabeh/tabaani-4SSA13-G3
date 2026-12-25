
package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class OptimisationTransportServiceTest {

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private CovoiturageClient covoiturageClient;

    @Mock
    private LocationClient locationClient;

    private OptimisationTransportService service;

    private Lieu lieu;

    private final LocalDateTime depart =
            LocalDateTime.of(2027, 1, 10, 7, 0);

    @BeforeEach
    void setUp() {

        service = new OptimisationTransportService(
                lieuRepository,
                covoiturageClient,
                locationClient,
                new OptimiseurTransport()
        );

        lieu = new Lieu();
        lieu.setId(1L);
        lieu.setNom("Plage de Tabarka");
    }

    // Méthodes utilitaires

    private void lieuExiste() {
        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));
    }

    private OptimisationTransportRequest demande(
            int personnes,
            int conducteurs,
            String budget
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
            int places
    ) {

        return new VehiculeDisponibleDto(
                id,
                "Toyota",
                "Yaris",
                places,
                "Tunis",
                new BigDecimal("90"),
                new BigDecimal("300"),
                "DISPONIBLE"
        );
    }

    private void simulerCovoiturages(
            List<TrajetDisponibleDto> trajets
    ) {

        when(covoiturageClient.rechercherTrajetsDisponibles(
                anyString(),
                anyString(),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(trajets);
    }

    private void simulerVehicules(
            List<VehiculeDisponibleDto> vehicules
    ) {

        when(locationClient.rechercherVehiculesDisponibles(
                anyString(),
                anyString(),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(vehicules);
    }

    private void simulerDevis(
            Long id,
            String prix,
            String caution
    ) {

        when(locationClient.obtenirDevis(
                eq(id),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(
                new DevisLocationDto(
                        id,
                        true,
                        new BigDecimal(prix),
                        new BigDecimal(caution)
                )
        );
    }

    // TEST 1 : lieu inexistant

    @Test
    void doitRefuserLieuInexistant() {

        when(lieuRepository.findById(99L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        99L, demande(3, 0, "100")
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                covoiturageClient,
                locationClient
        );
    }

    // TEST 2 : covoiturage économique

    @Test
    void doitRecommanderCovoiturageEconomique() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 3, "12"),
                trajet(2L, 3, "20")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(3, 0, "100")
        );

        assertTrue(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());

        assertEquals(
                "COVOITURAGE",
                resultat.solutionRecommandee().typeSolution()
        );

        assertEquals(0, new BigDecimal("36")
                .compareTo(
                        resultat.solutionRecommandee().coutTotal()
                ));

        verifyNoInteractions(locationClient);
    }

    // TEST 3 : combinaison de deux covoiturages

    @Test
    void doitCombinerDeuxCovoiturages() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 4, "10"),
                trajet(2L, 3, "15")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(7, 0, "200")
        );

        assertTrue(resultat.solutionTrouvee());

        var solution = resultat.solutionRecommandee();

        assertEquals(7, solution.nombrePersonnes());
        assertEquals(2, solution.nombreVehicules());

        assertEquals(0, new BigDecimal("85")
                .compareTo(solution.coutTotal()));
    }

    // TEST 4 : location uniquement

    @Test
    void doitRecommanderLocation() {

        lieuExiste();

        simulerCovoiturages(List.of());

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        simulerDevis(10L, "90", "300");

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "100")
        );

        assertTrue(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());

        var solution = resultat.solutionRecommandee();

        assertEquals("LOCATION", solution.typeSolution());

        assertEquals(0, new BigDecimal("90")
                .compareTo(solution.coutTotal()));

        assertEquals(0, new BigDecimal("300")
                .compareTo(solution.cautionTotale()));
    }

    // TEST 5 : solution mixte

    @Test
    void doitRecommanderSolutionMixte() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 3, "12")
        ));

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        simulerDevis(10L, "90", "300");

        var resultat = service.optimiserTransport(
                1L, demande(7, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());

        var solution = resultat.solutionRecommandee();

        assertEquals("MIXTE", solution.typeSolution());
        assertEquals(7, solution.nombrePersonnes());
        assertEquals(2, solution.nombreVehicules());

        assertEquals(0, new BigDecimal("114")
                .compareTo(solution.coutTotal()));
    }

    // TEST 6 : calcul des économies

    @Test
    void doitCalculerEconomieRealisee() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 3, "12")
        ));

        simulerVehicules(List.of(
                vehicule(10L, 5),
                vehicule(11L, 7)
        ));

        simulerDevis(10L, "90", "300");
        simulerDevis(11L, "180", "500");

        var resultat = service.optimiserTransport(
                1L, demande(7, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());

        assertEquals(0, new BigDecimal("66")
                .compareTo(resultat.economieRealisee()));
    }

    // TEST 7 : aucune offre disponible

    @Test
    void doitGererAbsenceOffres() {

        lieuExiste();

        simulerCovoiturages(List.of());
        simulerVehicules(List.of());

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertFalse(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());
        assertNull(resultat.solutionRecommandee());
        assertTrue(resultat.alternatives().isEmpty());
    }

    // TEST 8 : budget insuffisant

    @Test
    void doitRefuserBudgetInsuffisant() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 3, "20")
        ));

        var resultat = service.optimiserTransport(
                1L, demande(3, 0, "30")
        );

        assertFalse(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());
    }

    // TEST 9 : trajet annulé

    @Test
    void doitIgnorerTrajetAnnule() {

        lieuExiste();

        var trajetAnnule = new TrajetDisponibleDto(
                1L,
                "Tunis",
                "Tabarka",
                depart.plusHours(1),
                depart.plusHours(4),
                5,
                new BigDecimal("10"),
                "ANNULE"
        );

        simulerCovoiturages(List.of(trajetAnnule));

        var resultat = service.optimiserTransport(
                1L, demande(3, 0, "100")
        );

        assertFalse(resultat.solutionTrouvee());
    }

    // TEST 10 : mauvaise destination

    @Test
    void doitIgnorerMauvaiseDestination() {

        lieuExiste();

        var trajetInvalide = new TrajetDisponibleDto(
                1L,
                "Tunis",
                "Sousse",
                depart.plusHours(1),
                depart.plusHours(4),
                5,
                new BigDecimal("10"),
                "PROGRAMME"
        );

        simulerCovoiturages(List.of(trajetInvalide));

        var resultat = service.optimiserTransport(
                1L, demande(3, 0, "100")
        );

        assertFalse(resultat.solutionTrouvee());
    }

    // TEST 11 : trajet hors créneau

    @Test
    void doitIgnorerTrajetHorsCreneau() {

        lieuExiste();

        var trajetRetard = new TrajetDisponibleDto(
                1L,
                "Tunis",
                "Tabarka",
                depart.plusHours(1),
                depart.plusHours(8),
                5,
                new BigDecimal("10"),
                "PROGRAMME"
        );

        simulerCovoiturages(List.of(trajetRetard));

        var resultat = service.optimiserTransport(
                1L, demande(3, 0, "100")
        );

        assertFalse(resultat.solutionTrouvee());
    }

    // TEST 12 : véhicule indisponible

    @Test
    void doitIgnorerVehiculeIndisponible() {

        lieuExiste();

        simulerCovoiturages(List.of());

        var voiture = new VehiculeDisponibleDto(
                10L,
                "Toyota",
                "Yaris",
                5,
                "Tunis",
                new BigDecimal("90"),
                new BigDecimal("300"),
                "INDISPONIBLE"
        );

        simulerVehicules(List.of(voiture));

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertFalse(resultat.solutionTrouvee());

        verify(locationClient, never()).obtenirDevis(
                anyLong(), any(), any()
        );
    }

    // TEST 13 : véhicule dupliqué

    @Test
    void doitDemanderUnSeulDevisParVehicule() {

        lieuExiste();

        simulerCovoiturages(List.of());

        var voiture = vehicule(10L, 5);

        simulerVehicules(List.of(voiture, voiture));

        simulerDevis(10L, "90", "300");

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());

        verify(locationClient, times(1)).obtenirDevis(
                10L,
                depart,
                depart.plusHours(13)
        );
    }

    // TEST 14 : devis invalide

    @Test
    void doitIgnorerDevisInvalide() {

        lieuExiste();

        simulerCovoiturages(List.of());

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        when(locationClient.obtenirDevis(
                eq(10L), any(), any()
        )).thenReturn(
                new DevisLocationDto(
                        99L,
                        true,
                        new BigDecimal("90"),
                        new BigDecimal("300")
                )
        );

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertFalse(resultat.solutionTrouvee());
        assertTrue(resultat.resultatPartiel());
    }

    // TEST 15 : prix du devis négatif

    @Test
    void doitIgnorerDevisPrixNegatif() {

        lieuExiste();

        simulerCovoiturages(List.of());

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        simulerDevis(10L, "-90", "300");

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertFalse(resultat.solutionTrouvee());
        assertTrue(resultat.resultatPartiel());
    }

    // TEST 16 : devis non disponible

    @Test
    void doitIgnorerDevisNonDisponible() {

        lieuExiste();

        simulerCovoiturages(List.of());

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        when(locationClient.obtenirDevis(
                eq(10L), any(), any()
        )).thenReturn(
                new DevisLocationDto(
                        10L, false, null, null
                )
        );

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertFalse(resultat.solutionTrouvee());
        assertFalse(resultat.resultatPartiel());
    }

    // TEST 17 : panne de Covoiturage

    @Test
    void doitContinuerSiCovoiturageIndisponible() {

        lieuExiste();

        when(covoiturageClient.rechercherTrajetsDisponibles(
                anyString(), anyString(), any(), any()
        )).thenThrow(mock(FeignException.class));

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        simulerDevis(10L, "90", "300");

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());
        assertTrue(resultat.resultatPartiel());

        assertEquals(
                "LOCATION",
                resultat.solutionRecommandee().typeSolution()
        );
    }

    // TEST 18 : panne de Location

    @Test
    void doitContinuerSiLocationIndisponible() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 5, "12")
        ));

        when(locationClient.rechercherVehiculesDisponibles(
                anyString(), anyString(), any(), any()
        )).thenThrow(mock(FeignException.class));

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());
        assertTrue(resultat.resultatPartiel());

        assertEquals(
                "COVOITURAGE",
                resultat.solutionRecommandee().typeSolution()
        );
    }

    // TEST 19 : panne des deux services

    @Test
    void doitRetourner503SiDeuxServicesIndisponibles() {

        lieuExiste();

        when(covoiturageClient.rechercherTrajetsDisponibles(
                anyString(), anyString(), any(), any()
        )).thenThrow(mock(FeignException.class));

        when(locationClient.rechercherVehiculesDisponibles(
                anyString(), anyString(), any(), any()
        )).thenThrow(mock(FeignException.class));

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        1L, demande(5, 1, "200")
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );
    }

    // TEST 20 : réponse nulle de Covoiturage

    @Test
    void doitGererReponseCovoiturageNulle() {

        lieuExiste();

        simulerCovoiturages(null);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> service.optimiserTransport(
                        1L, demande(5, 0, "200")
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );
    }

    // TEST 21 : vérification du contrat OpenFeign

    @Test
    void doitTransmettreParametresCorrects() {

        lieuExiste();

        simulerCovoiturages(List.of());
        simulerVehicules(List.of());

        service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        verify(covoiturageClient).rechercherTrajetsDisponibles(
                "Tunis",
                "Tabarka",
                depart,
                depart.plusHours(5)
        );

        verify(locationClient).rechercherVehiculesDisponibles(
                "Tunis",
                "DISPONIBLE",
                depart,
                depart.plusHours(13)
        );
    }

    // TEST 22 : panne lors de la récupération du devis

    @Test
    void doitGererPanneDevisLocation() {

        lieuExiste();

        simulerCovoiturages(List.of(
                trajet(1L, 5, "12")
        ));

        simulerVehicules(List.of(
                vehicule(10L, 5)
        ));

        when(locationClient.obtenirDevis(
                eq(10L), any(), any()
        )).thenThrow(mock(FeignException.class));

        var resultat = service.optimiserTransport(
                1L, demande(5, 1, "200")
        );

        assertTrue(resultat.solutionTrouvee());
        assertTrue(resultat.resultatPartiel());

        assertEquals(
                "COVOITURAGE",
                resultat.solutionRecommandee().typeSolution()
        );
    }
}
