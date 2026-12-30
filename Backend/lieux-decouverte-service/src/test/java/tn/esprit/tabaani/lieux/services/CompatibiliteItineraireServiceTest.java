package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.EtapeDistanteDto;
import tn.esprit.tabaani.lieux.services.CompatibiliteItineraireService.Demande;
import tn.esprit.tabaani.lieux.services.CompatibiliteItineraireService.Resultat;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompatibiliteItineraireServiceTest {

    @Mock
    private ILieuService lieuService;

    @Mock
    private VoyagesClient voyagesClient;

    @InjectMocks
    private CompatibiliteItineraireService service;

    private static final Long LIEU_ID = 2L;
    private static final Long VOYAGE_ID = 10L;

    private static final LocalDateTime DEPART =
            LocalDateTime.of(2027, 1, 10, 10, 0);

    // ==========================================
    // Données communes aux tests
    // ==========================================

    private Demande demandeStandard() {

        return new Demande(
                VOYAGE_ID,
                20L,
                21L,
                60,
                30,
                30
        );
    }

    private List<EtapeDistanteDto> creerEtapes(
            LocalDateTime arriveeSuivante
    ) {

        return List.of(

                new EtapeDistanteDto(
                        20L,
                        1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        21L,
                        2,
                        arriveeSuivante,
                        arriveeSuivante.plusHours(1),
                        5L
                )
        );
    }

    // ==========================================
    // TEST 1 - Lieu compatible
    // ==========================================

    @Test
    void doitRetournerLieuCompatible() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusHours(3))
                );

        Resultat resultat = service.verifier(
                LIEU_ID,
                demandeStandard()
        );

        assertTrue(resultat.compatible());

        assertEquals(180L,
                resultat.minutesDisponibles());

        assertEquals(120L,
                resultat.minutesNecessaires());

        assertEquals(0L,
                resultat.minutesManquantes());

        assertEquals(DEPART.plusMinutes(30),
                resultat.debutVisitePropose());

        assertEquals(DEPART.plusMinutes(90),
                resultat.finVisitePropose());

        assertEquals(LIEU_ID, resultat.lieuId());

        assertEquals(VOYAGE_ID, resultat.voyageId());

        verify(lieuService)
                .afficherLieuParId(LIEU_ID);

        verify(voyagesClient)
                .listerEtapes(VOYAGE_ID);
    }

    // ==========================================
    // TEST 2 - Temps insuffisant
    // ==========================================

    @Test
    void doitRetournerLieuIncompatible() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusMinutes(90))
                );

        Resultat resultat = service.verifier(
                LIEU_ID,
                demandeStandard()
        );

        assertFalse(resultat.compatible());

        assertEquals(90L,
                resultat.minutesDisponibles());

        assertEquals(120L,
                resultat.minutesNecessaires());

        assertEquals(30L,
                resultat.minutesManquantes());

        assertNull(resultat.debutVisitePropose());

        assertNull(resultat.finVisitePropose());
    }

    // ==========================================
    // TEST 3 - Temps exactement suffisant
    // ==========================================

    @Test
    void doitAccepterTempsExactementSuffisant() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusHours(2))
                );

        Resultat resultat = service.verifier(
                LIEU_ID,
                demandeStandard()
        );

        assertTrue(resultat.compatible());

        assertEquals(120L,
                resultat.minutesDisponibles());

        assertEquals(120L,
                resultat.minutesNecessaires());

        assertEquals(0L,
                resultat.minutesManquantes());
    }

    // ==========================================
    // TEST 4 - Aucun temps de déplacement
    // ==========================================

    @Test
    void doitAccepterTrajetsDeZeroMinute() {

        Demande demande = new Demande(
                VOYAGE_ID,
                20L,
                21L,
                60,
                0,
                0
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusHours(1))
                );

        Resultat resultat = service.verifier(
                LIEU_ID,
                demande
        );

        assertTrue(resultat.compatible());

        assertEquals(DEPART,
                resultat.debutVisitePropose());

        assertEquals(DEPART.plusHours(1),
                resultat.finVisitePropose());
    }

    // ==========================================
    // TEST 5 - Lieu inexistant
    // ==========================================

    @Test
    void doitRefuserLieuInexistant() {

        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Lieu introuvable"
        )).when(lieuService)
                .afficherLieuParId(LIEU_ID);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(voyagesClient);
    }

    // ==========================================
    // TEST 6 - Réponse distante invalide
    // ==========================================

    @Test
    void doitRefuserReponseVoyagesNulle() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(null);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 7 - Nombre insuffisant d'étapes
    // ==========================================

    @Test
    void doitRefuserVoyageSansDeuxEtapes() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(List.of());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 8 - Étapes identiques
    // ==========================================

    @Test
    void doitRefuserEtapesIdentiques() {

        Demande demande = new Demande(
                VOYAGE_ID,
                20L,
                20L,
                60,
                30,
                30
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusHours(3))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demande
                        )
                );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 9 - Étapes non consécutives
    // ==========================================

    @Test
    void doitRefuserEtapesNonConsecutives() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        20L, 1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        22L, 2,
                        DEPART.plusHours(1),
                        DEPART.plusHours(2),
                        6L
                ),

                new EtapeDistanteDto(
                        21L, 3,
                        DEPART.plusHours(4),
                        DEPART.plusHours(5),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 10 - Horaires incohérents
    // ==========================================

    @Test
    void doitRefuserHorairesIncoherents() {

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.minusMinutes(30))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 11 - Horaires manquants
    // ==========================================

    @Test
    void doitRefuserHorairesManquants() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        20L, 1,
                        DEPART.minusHours(1),
                        null,
                        4L
                ),

                new EtapeDistanteDto(
                        21L, 2,
                        DEPART.plusHours(3),
                        DEPART.plusHours(4),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 12 - Voyage introuvable
    // ==========================================

    @Test
    void doitGererVoyageIntrouvable() {

        FeignException.NotFound erreur =
                mock(FeignException.NotFound.class);

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 13 - Voyages indisponible
    // ==========================================

    @Test
    void doitGererVoyagesIndisponible() {

        FeignException.ServiceUnavailable erreur =
                mock(FeignException.ServiceUnavailable.class);

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 14 - Erreur interne distante
    // ==========================================

    @Test
    void doitGererErreurInterneVoyages() {

        FeignException.InternalServerError erreur =
                mock(FeignException.InternalServerError.class);

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 15 - Étapes dans le désordre
    // ==========================================

    @Test
    void doitTrierEtapesAutomatiquement() {

        List<EtapeDistanteDto> etapes =
                creerEtapes(DEPART.plusHours(3));

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(List.of(
                        etapes.get(1),
                        etapes.get(0)
                ));

        Resultat resultat = service.verifier(
                LIEU_ID,
                demandeStandard()
        );

        assertTrue(resultat.compatible());

        assertEquals(180L,
                resultat.minutesDisponibles());

        assertEquals(120L,
                resultat.minutesNecessaires());

        assertEquals(0L,
                resultat.minutesManquantes());

        assertEquals(
                DEPART.plusMinutes(30),
                resultat.debutVisitePropose()
        );

        assertEquals(
                DEPART.plusMinutes(90),
                resultat.finVisitePropose()
        );
    }

    // ==========================================
    // TEST 16 - Étape nulle
    // ==========================================

    @Test
    void doitRefuserEtapeNulle() {

        List<EtapeDistanteDto> etapes = Arrays.asList(

                new EtapeDistanteDto(
                        20L, 1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                null
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 17 - Identifiant nul
    // ==========================================

    @Test
    void doitRefuserIdentifiantEtapeNul() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        null, 1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        21L, 2,
                        DEPART.plusHours(3),
                        DEPART.plusHours(4),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 18 - Ordre nul
    // ==========================================

    @Test
    void doitRefuserOrdreEtapeNul() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        20L, null,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        21L, 2,
                        DEPART.plusHours(3),
                        DEPART.plusHours(4),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 19 - Identifiants dupliqués
    // ==========================================

    @Test
    void doitRefuserIdentifiantsDupliques() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        20L, 1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        20L, 2,
                        DEPART.plusHours(3),
                        DEPART.plusHours(4),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 20 - Ordres dupliqués
    // ==========================================

    @Test
    void doitRefuserOrdresDupliques() {

        List<EtapeDistanteDto> etapes = List.of(

                new EtapeDistanteDto(
                        20L, 1,
                        DEPART.minusHours(1),
                        DEPART,
                        4L
                ),

                new EtapeDistanteDto(
                        21L, 1,
                        DEPART.plusHours(3),
                        DEPART.plusHours(4),
                        5L
                )
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(etapes);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.BAD_GATEWAY,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 21 - Timeout du service Voyages
    // ==========================================

    @Test
    void doitGererTimeoutVoyages() {

        NoFallbackAvailableException erreur =
                new NoFallbackAvailableException(
                        "Timeout Voyages",
                        new TimeoutException(
                                "Délai dépassé"
                        )
                );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 22 - Circuit Breaker ouvert
    // ==========================================

    @Test
    void doitGererCircuitBreakerOuvert() {

        CallNotPermittedException erreur =
                mock(CallNotPermittedException.class);

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 23 - Erreur de connexion OpenFeign
    // ==========================================

    @Test
    void doitGererErreurConnexionFeign() {

        RetryableException erreur =
                mock(RetryableException.class);

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenThrow(erreur);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demandeStandard()
                        )
                );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode());
    }

    // ==========================================
    // TEST 24 - Étape précédente inexistante
    // ==========================================

    @Test
    void doitRefuserEtapePrecedenteInexistante() {

        Demande demande = new Demande(
                VOYAGE_ID,
                999999L,
                21L,
                60,
                30,
                30
        );

        when(voyagesClient.listerEtapes(VOYAGE_ID))
                .thenReturn(
                        creerEtapes(DEPART.plusHours(3))
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.verifier(
                                LIEU_ID,
                                demande
                        )
                );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }
}