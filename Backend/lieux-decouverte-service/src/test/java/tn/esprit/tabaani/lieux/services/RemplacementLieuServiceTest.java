
package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.clients.CovoiturageClient;
import tn.esprit.tabaani.lieux.clients.VoyagesClient;
import tn.esprit.tabaani.lieux.dto.*;
import tn.esprit.tabaani.lieux.entities.*;
import tn.esprit.tabaani.lieux.repositories.FermetureLieuRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RemplacementLieuServiceTest {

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

    private Lieu lieuInitial;
    private Lieu lieuAlternatif;
    private RemplacementLieuRequest demande;

    private final LocalDateTime debut =
            LocalDateTime.of(2027, 1, 10, 9, 0);

    private final LocalDateTime fin =
            debut.plusHours(5);

    @BeforeEach
    void setUp() {

        Categorie categorie = new Categorie();
        categorie.setId(1L);
        categorie.setNom("Nature");

        lieuInitial = new Lieu();
        lieuInitial.setId(1L);
        lieuInitial.setNom("Lieu initial");
        lieuInitial.setAdresse("Tunis");
        lieuInitial.setLatitude(36.80);
        lieuInitial.setLongitude(10.18);
        lieuInitial.setCategorie(categorie);

        lieuAlternatif = new Lieu();
        lieuAlternatif.setId(2L);
        lieuAlternatif.setNom("Lieu alternatif");
        lieuAlternatif.setAdresse("Ariana");
        lieuAlternatif.setLatitude(36.86);
        lieuAlternatif.setLongitude(10.19);
        lieuAlternatif.setCategorie(categorie);

        demande = new RemplacementLieuRequest(
                100L,
                10L,
                11L,
                12L,
                "Tunis",
                3,
                60,
                new BigDecimal("100"),
                List.of(
                        new RemplacementLieuRequest.AccesLieu(
                                2L,
                                "Ariana",
                                10,
                                20
                        )
                )
        );

        when(lieuService.afficherLieuParId(1L))
                .thenReturn(lieuInitial);
    }

    // ==========================================
    // Donnees simulees
    // ==========================================

    private List<EtapeDistanteDto> creerEtapes(
            Long lieuConcerneId
    ) {

        return List.of(
                new EtapeDistanteDto(
                        10L, 1,
                        debut.minusHours(1),
                        debut,
                        3L
                ),
                new EtapeDistanteDto(
                        11L, 2,
                        debut.plusHours(1),
                        debut.plusHours(2),
                        lieuConcerneId
                ),
                new EtapeDistanteDto(
                        12L, 3,
                        fin,
                        fin.plusHours(1),
                        4L
                )
        );
    }

    private void simulerVoyage() {

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(creerEtapes(1L));
    }

    private void simulerFermeture() {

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

        when(lieuRepository.findByCategorie_IdAndIdNot(
                1L, 1L
        )).thenReturn(List.of(lieuAlternatif));

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of());
    }

    private void simulerTrajet(
            int places,
            BigDecimal prix,
            LocalDateTime arrivee
    ) {

        TrajetDisponibleDto trajet =
                new TrajetDisponibleDto(
                        50L,
                        "Tunis",
                        "Ariana",
                        debut.plusMinutes(15),
                        arrivee,
                        places,
                        prix,
                        "PROGRAMME"
                );

        when(covoiturageClient
                .rechercherTrajetsDisponibles(
                        "Tunis",
                        "Ariana",
                        debut,
                        fin
                ))
                .thenReturn(List.of(trajet));
    }

    // ==========================================
    // TEST 1 - Lieu initial disponible
    // ==========================================

    @Test
    void lieuDisponible_aucunRemplacement() {

        simulerVoyage();

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.lieuFerme());
        assertFalse(resultat.remplacementTrouve());
        assertEquals(0, resultat.nombreAlternatives());
        assertNull(resultat.meilleureAlternative());

        verifyNoInteractions(covoiturageClient);
    }

    // ==========================================
    // TEST 2 - Remplacement trouve
    // ==========================================

    @Test
    void lieuFerme_remplacementTrouve() {

        simulerVoyage();
        simulerFermeture();

        simulerTrajet(
                4,
                new BigDecimal("20"),
                debut.plusHours(1)
        );

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(1L, demande);

        assertTrue(resultat.lieuFerme());
        assertTrue(resultat.remplacementTrouve());
        assertEquals(1, resultat.nombreAlternatives());

        assertNotNull(resultat.meilleureAlternative());

        assertEquals(
                2L,
                resultat.meilleureAlternative().lieuId()
        );

        assertEquals(
                0,
                new BigDecimal("60").compareTo(
                        resultat.meilleureAlternative()
                                .coutTotalTransport()
                )
        );

        verify(voyagesClient).listerEtapes(100L);

        verify(covoiturageClient)
                .rechercherTrajetsDisponibles(
                        "Tunis", "Ariana", debut, fin
                );
    }

    // ==========================================
    // TEST 3 - Etape et lieu incompatibles
    // ==========================================

    @Test
    void etapeIncorrecte_erreur400() {

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(creerEtapes(99L));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.rechercherRemplacement(
                                1L, demande
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(covoiturageClient);
    }

    // ==========================================
    // TEST 4 - Etapes non consecutives
    // ==========================================

    @Test
    void etapesNonConsecutives_erreur400() {

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(List.of(
                        new EtapeDistanteDto(
                                10L, 1,
                                debut.minusHours(1),
                                debut,
                                3L
                        ),
                        new EtapeDistanteDto(
                                11L, 2,
                                debut.plusHours(1),
                                debut.plusHours(2),
                                1L
                        ),
                        new EtapeDistanteDto(
                                99L, 3,
                                fin,
                                fin.plusHours(1),
                                4L
                        )
                ));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.rechercherRemplacement(
                                1L, demande
                        )
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // TEST 5 - Budget insuffisant
    // ==========================================

    @Test
    void budgetInsuffisant_aucuneAlternative() {

        simulerVoyage();
        simulerFermeture();

        simulerTrajet(
                4,
                new BigDecimal("50"),
                debut.plusHours(1)
        );

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(1L, demande);

        assertTrue(resultat.lieuFerme());
        assertFalse(resultat.remplacementTrouve());
        assertEquals(0, resultat.nombreAlternatives());
    }

    // ==========================================
    // TEST 6 - Places insuffisantes
    // ==========================================

    @Test
    void placesInsuffisantes_aucuneAlternative() {

        simulerVoyage();
        simulerFermeture();

        simulerTrajet(
                2,
                new BigDecimal("20"),
                debut.plusHours(1)
        );

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.remplacementTrouve());
        assertEquals(0, resultat.nombreAlternatives());
    }

    // ==========================================
    // TEST 7 - Horaires incompatibles
    // ==========================================

    @Test
    void horairesIncompatibles_aucuneAlternative() {

        simulerVoyage();
        simulerFermeture();

        simulerTrajet(
                4,
                new BigDecimal("20"),
                fin.minusMinutes(30)
        );

        RemplacementLieuResponse resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.remplacementTrouve());
        assertEquals(0, resultat.nombreAlternatives());
    }

    // ==========================================
    // TEST 8 - Voyages indisponible
    // ==========================================

    @Test
    void voyagesIndisponible_erreur503() {

        when(voyagesClient.listerEtapes(100L))
                .thenThrow(
                        mock(FeignException.ServiceUnavailable.class)
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.rechercherRemplacement(
                                1L, demande
                        )
                );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // TEST 9 - Covoiturage indisponible
    // ==========================================

    @Test
    void covoiturageIndisponible_erreur503() {

        simulerVoyage();
        simulerFermeture();

        when(covoiturageClient
                .rechercherTrajetsDisponibles(
                        "Tunis", "Ariana", debut, fin
                ))
                .thenThrow(
                        mock(FeignException.ServiceUnavailable.class)
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.rechercherRemplacement(
                                1L, demande
                        )
                );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE,
                exception.getStatusCode()
        );
    }
}
