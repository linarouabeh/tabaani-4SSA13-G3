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
import tn.esprit.tabaani.lieux.repositories.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RemplacementLieuServiceAvanceTest {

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
    private Lieu candidat;
    private Categorie categorie;
    private RemplacementLieuRequest demande;

    private final LocalDateTime debut =
            LocalDateTime.of(2027, 3, 10, 9, 0);

    private final LocalDateTime fin =
            debut.plusHours(5);

    @BeforeEach
    void setUp() {

        categorie = new Categorie();
        categorie.setId(1L);
        categorie.setNom("Nature");

        lieuInitial = creerLieu(1L, "Lieu initial");
        candidat = creerLieu(2L, "Lieu alternatif");

        demande = creerDemande(
                List.of(
                        new RemplacementLieuRequest.AccesLieu(
                                2L, "Ariana", 10, 20
                        )
                )
        );
    }

    private Lieu creerLieu(Long id, String nom) {

        Lieu lieu = new Lieu();

        lieu.setId(id);
        lieu.setNom(nom);
        lieu.setAdresse("Ariana");
        lieu.setLatitude(36.85);
        lieu.setLongitude(10.18);
        lieu.setCategorie(categorie);

        return lieu;
    }

    private RemplacementLieuRequest creerDemande(
            List<RemplacementLieuRequest.AccesLieu> acces
    ) {

        return new RemplacementLieuRequest(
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
    }

    private List<EtapeDistanteDto> etapes(Long lieuId) {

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
                        lieuId
                ),
                new EtapeDistanteDto(
                        12L, 3,
                        fin,
                        fin.plusHours(1),
                        4L
                )
        );
    }

    private void simulerLieuInitial() {

        when(lieuService.afficherLieuParId(1L))
                .thenReturn(lieuInitial);
    }

    private void simulerVoyage() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(etapes(1L));
    }

    private void simulerLieuFerme(List<Lieu> candidats) {

        simulerVoyage();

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
        )).thenReturn(candidats);
    }

    private void simulerCandidat() {

        simulerLieuFerme(List.of(candidat));

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of());
    }

    private TrajetDisponibleDto trajet(
            Long id,
            String statut,
            int places,
            String prix,
            LocalDateTime arrivee
    ) {

        return new TrajetDisponibleDto(
                id,
                "Tunis",
                "Ariana",
                debut.plusMinutes(15),
                arrivee,
                places,
                new BigDecimal(prix),
                statut
        );
    }

    private void simulerTrajets(
            List<TrajetDisponibleDto> trajets
    ) {

        when(covoiturageClient
                .rechercherTrajetsDisponibles(
                        "Tunis",
                        "Ariana",
                        debut,
                        fin
                ))
                .thenReturn(trajets);
    }

    private void verifierErreur(
            Long lieuId,
            HttpStatus statut
    ) {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.rechercherRemplacement(
                                lieuId, demande
                        )
                );

        assertEquals(statut, exception.getStatusCode());
    }

    // TEST 1

    @Test
    void lieuIdNegatif_erreur400() {

        verifierErreur(-1L, HttpStatus.BAD_REQUEST);

        verifyNoInteractions(lieuService, voyagesClient);
    }

    // TEST 2

    @Test
    void lieuIdZero_erreur400() {

        verifierErreur(0L, HttpStatus.BAD_REQUEST);
    }

    // TEST 3

    @Test
    void lieuIdNull_erreur400() {

        verifierErreur(null, HttpStatus.BAD_REQUEST);
    }

    // TEST 4

    @Test
    void etapesNonTriees_acceptees() {

        simulerLieuInitial();

        List<EtapeDistanteDto> liste =
                new ArrayList<>(etapes(1L));

        Collections.reverse(liste);

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(liste);

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.lieuFerme());
    }

    // TEST 5

    @Test
    void etapeSansLieuId_erreur502() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(etapes(null));

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 6

    @Test
    void reponseVoyagesNull_erreur502() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(null);

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 7

    @Test
    void etapeIdNegatif_erreur502() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(List.of(
                        new EtapeDistanteDto(
                                -10L, 1,
                                debut.minusHours(1),
                                debut,
                                3L
                        )
                ));

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 8

    @Test
    void ordresDupliques_erreur502() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenReturn(List.of(
                        new EtapeDistanteDto(
                                10L, 1,
                                debut.minusHours(1),
                                debut,
                                3L
                        ),
                        new EtapeDistanteDto(
                                11L, 1,
                                debut.plusHours(1),
                                debut.plusHours(2),
                                1L
                        )
                ));

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 9

    @Test
    void voyageIntrouvable_erreur404() {

        simulerLieuInitial();

        when(voyagesClient.listerEtapes(100L))
                .thenThrow(
                        mock(FeignException.NotFound.class)
                );

        verifierErreur(1L, HttpStatus.NOT_FOUND);
    }

    // TEST 10

    @Test
    void aucunCandidat_aucuneAlternative() {

        simulerLieuFerme(List.of());

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertTrue(resultat.lieuFerme());
        assertFalse(resultat.remplacementTrouve());

        verifyNoInteractions(covoiturageClient);
    }

    // TEST 11

    @Test
    void candidatSansAcces_aucuneAlternative() {

        Lieu autre = creerLieu(3L, "Autre lieu");

        simulerLieuFerme(List.of(autre));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.remplacementTrouve());

        assertTrue(
                resultat.message().contains(
                        "informations d'accès"
                )
        );

        verifyNoInteractions(covoiturageClient);
    }

    // TEST 12

    @Test
    void reponseCovoiturageNull_erreur502() {

        simulerCandidat();
        simulerTrajets(null);

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 13

    @Test
    void tousTrajetsInvalides_erreur502() {

        simulerCandidat();

        simulerTrajets(List.of(
                trajet(
                        -50L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                )
        ));

        verifierErreur(1L, HttpStatus.BAD_GATEWAY);
    }

    // TEST 14

    @Test
    void trajetInvalideIgnore_siAutreValide() {

        simulerCandidat();

        simulerTrajets(List.of(
                trajet(
                        -50L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                ),
                trajet(
                        51L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertTrue(resultat.remplacementTrouve());

        assertEquals(
                51L,
                resultat.meilleureAlternative().trajetId()
        );

        assertTrue(
                resultat.message().contains("invalides")
        );
    }

    // TEST 15

    @Test
    void trajetAnnule_ignore() {

        simulerCandidat();

        simulerTrajets(List.of(
                trajet(
                        50L, "ANNULE", 4, "20",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.remplacementTrouve());
    }

    // TEST 16

    @Test
    void meilleurTrajet_selonMarge() {

        simulerCandidat();

        simulerTrajets(List.of(
                trajet(
                        50L, "PROGRAMME", 4, "10",
                        debut.plusHours(2)
                ),
                trajet(
                        51L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertEquals(
                51L,
                resultat.meilleureAlternative().trajetId()
        );
    }

    // TEST 17

    @Test
    void memeMarge_trajetMoinsCher() {

        simulerCandidat();

        simulerTrajets(List.of(
                trajet(
                        50L, "PROGRAMME", 4, "25",
                        debut.plusHours(1)
                ),
                trajet(
                        51L, "PROGRAMME", 4, "15",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertEquals(
                51L,
                resultat.meilleureAlternative().trajetId()
        );
    }

    // TEST 18

    @Test
    void attendreReouvertureDuLieu() {

        simulerLieuFerme(List.of(candidat));

        FermetureLieu fermeture = new FermetureLieu();

        fermeture.setDateDebut(debut.plusMinutes(30));
        fermeture.setDateFin(debut.plusHours(2));

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of(fermeture));

        simulerTrajets(List.of(
                trajet(
                        50L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertTrue(resultat.remplacementTrouve());

        assertEquals(
                debut.plusHours(2),
                resultat.meilleureAlternative().debutVisite()
        );
    }

    // TEST 19

    @Test
    void candidatFermeToutLeCreneau_ignore() {

        simulerLieuFerme(List.of(candidat));

        FermetureLieu fermeture = new FermetureLieu();

        fermeture.setDateDebut(debut);
        fermeture.setDateFin(fin.plusHours(1));

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of(fermeture));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertFalse(resultat.remplacementTrouve());

        verifyNoInteractions(covoiturageClient);
    }

    // TEST 20

    @Test
    void deuxLieuxMemeVille_unSeulAppelFeign() {

        Lieu autre = creerLieu(3L, "Autre lieu");

        demande = creerDemande(List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", 10, 20
                ),
                new RemplacementLieuRequest.AccesLieu(
                        3L, "Ariana", 10, 20
                )
        ));

        simulerLieuFerme(List.of(candidat, autre));

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of());

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(3L))
                .thenReturn(List.of());

        simulerTrajets(List.of(
                trajet(
                        50L, "PROGRAMME", 4, "20",
                        debut.plusHours(1)
                )
        ));

        var resultat =
                service.rechercherRemplacement(1L, demande);

        assertEquals(2, resultat.nombreAlternatives());

        verify(covoiturageClient, times(1))
                .rechercherTrajetsDisponibles(
                        "Tunis", "Ariana", debut, fin
                );
    }
}