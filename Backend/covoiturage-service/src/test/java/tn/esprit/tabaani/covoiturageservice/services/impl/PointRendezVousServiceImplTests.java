package tn.esprit.tabaani.covoiturageservice.services.impl;

import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.tabaani.covoiturageservice.clients.LieuClient;
import tn.esprit.tabaani.covoiturageservice.dto.LieuDto;
import tn.esprit.tabaani.covoiturageservice.dto.PointRendezVousDto;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PointRendezVousServiceImplTests {

    private static final double LATITUDE_REF = 36.86000;
    private static final double LONGITUDE_REF = 10.19500;

    private static final String CATEGORIES =
            "PARKING,PLACE_PUBLIQUE,STATION_SERVICE";

    @Mock
    private LieuClient lieuClient;

    @Mock
    private TrajetRepository trajetRepository;

    private PointRendezVousServiceImpl service;

    @BeforeEach
    void preparer() {

        service = new PointRendezVousServiceImpl(
                lieuClient,
                trajetRepository,
                CATEGORIES
        );

        Trajet trajet = mock(Trajet.class);

        lenient().when(trajetRepository.findById(1L))
                .thenReturn(Optional.of(trajet));
    }

    // Création d'une catégorie compatible avec le nouveau DTO
    private LieuDto.CategorieDto categorie(String nom) {

        return new LieuDto.CategorieDto(
                1L,
                nom,
                null
        );
    }

    // Création d'un lieu de test
    private LieuDto lieu(
            long id,
            String nom,
            double latitude,
            String categorie
    ) {

        return new LieuDto(
                id,
                nom,
                "Adresse " + nom,
                "Description de test",
                latitude,
                LONGITUDE_REF,
                categorie(categorie),
                List.of(new LieuDto.TagDto(1L, "test"))
        );
    }

    // Données de référence simulées
    private List<LieuDto> lieuxDeReference() {

        return List.of(

                lieu(1L, "Parking A",
                        36.86270, "PARKING"),

                lieu(2L, "Place B",
                        36.86675, "PLACE_PUBLIQUE"),

                lieu(3L, "Parking C",
                        36.89600, "PARKING"),

                lieu(4L, "Musee D",
                        36.86180, "Culture"),

                // Lieu sans identifiant
                new LieuDto(
                        null,
                        "Sans id",
                        "Adresse",
                        null,
                        36.9,
                        10.2,
                        categorie("PARKING"),
                        null
                ),

                // Lieu sans coordonnées
                new LieuDto(
                        6L,
                        "Sans coords",
                        "Adresse",
                        null,
                        null,
                        null,
                        categorie("PARKING"),
                        null
                ),

                // Coordonnées non valides
                new LieuDto(
                        7L,
                        "Coordonnees non finies",
                        "Adresse",
                        null,
                        Double.NaN,
                        10.2,
                        categorie("PARKING"),
                        null
                )
        );
    }

    private List<PointRendezVousDto> recommander(double rayonKm) {

        when(lieuClient.lister())
                .thenReturn(lieuxDeReference());

        return service.recommander(
                1L,
                LATITUDE_REF,
                LONGITUDE_REF,
                rayonKm
        );
    }

    // TEST 1 : rayon de 2 km
    @Test
    void rayonDeuxKmRetourneParkingAPuisPlaceBAvecParkingARecommande() {

        List<PointRendezVousDto> resultats = recommander(2.0);

        assertEquals(2, resultats.size());

        assertEquals("Parking A", resultats.get(0).nom());
        assertTrue(resultats.get(0).recommande());

        assertEquals("Place B", resultats.get(1).nom());
        assertFalse(resultats.get(1).recommande());

        assertEquals(
                300,
                resultats.get(0).distanceMetres(),
                5.0
        );

        assertEquals(
                751,
                resultats.get(1).distanceMetres(),
                5.0
        );
    }

    // TEST 2 : rayon de 500 mètres
    @Test
    void rayonZeroCinqKmRetourneUniquementParkingA() {

        List<PointRendezVousDto> resultats = recommander(0.5);

        assertEquals(1, resultats.size());
        assertEquals("Parking A", resultats.get(0).nom());
        assertTrue(resultats.get(0).recommande());
    }

    // TEST 3 : aucun lieu compatible
    @Test
    void rayonZeroUnKmRetourneUneListeVide() {

        assertTrue(recommander(0.1).isEmpty());
    }

    // TEST 4 : tri des trois lieux par distance
    @Test
    void rayonCinqKmRetourneParkingAPlaceBPuisParkingCTriesParDistance() {

        List<PointRendezVousDto> resultats = recommander(5.0);

        assertEquals(3, resultats.size());

        assertEquals("Parking A", resultats.get(0).nom());
        assertEquals("Place B", resultats.get(1).nom());
        assertEquals("Parking C", resultats.get(2).nom());

        assertEquals(
                4003,
                resultats.get(2).distanceMetres(),
                15.0
        );

        assertTrue(resultats.get(0).recommande());
        assertFalse(resultats.get(1).recommande());
        assertFalse(resultats.get(2).recommande());
    }

    // TEST 5 : exclusion des lieux invalides
    @Test
    void museeEtLieuxInvalidesSontToujoursExclusQuelQueSoitLeRayon() {

        List<PointRendezVousDto> resultats = recommander(400.0);

        assertEquals(3, resultats.size());

        assertTrue(resultats.stream()
                .noneMatch(p -> "Musee D".equals(p.nom())));

        assertTrue(resultats.stream()
                .noneMatch(p -> p.nom().startsWith("Sans")));

        assertTrue(resultats.stream()
                .noneMatch(p -> p.nom().startsWith("Coordonnees")));
    }

    // TEST 6 : catégorie insensible à la casse et aux espaces
    @Test
    void categorieAutoriseeEstInsensibleALaCasseEtAuxEspaces() {

        when(lieuClient.lister()).thenReturn(List.of(

                new LieuDto(
                        10L,
                        "Parking E",
                        "adresse",
                        null,
                        36.8605,
                        LONGITUDE_REF,
                        categorie(" parking "),
                        List.of()
                )
        ));

        List<PointRendezVousDto> resultats =
                service.recommander(
                        1L,
                        LATITUDE_REF,
                        LONGITUDE_REF,
                        2.0
                );

        assertEquals(1, resultats.size());
        assertEquals("Parking E", resultats.get(0).nom());
    }

    // TEST 7 : trajet inexistant
    @Test
    void trajetInexistantRenvoie404() {

        when(trajetRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException erreur = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        99L,
                        LATITUDE_REF,
                        LONGITUDE_REF,
                        2.0
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND.value(),
                erreur.getStatusCode().value()
        );
    }

    // TEST 8 : paramètres invalides
    @Test
    void parametresInvalidesRenvoient400() {

        assertRayonInvalide(0.0);
        assertRayonInvalide(-1.0);
        assertRayonInvalide(Double.NaN);

        assertEquals(400, statutPour(91.0, 0.0, 2.0));
        assertEquals(400, statutPour(-91.0, 0.0, 2.0));
        assertEquals(400, statutPour(Double.NaN, 0.0, 2.0));
        assertEquals(400, statutPour(0.0, 181.0, 2.0));

        assertEquals(
                400,
                statutPour(0.0, Double.NEGATIVE_INFINITY, 2.0)
        );
    }

    private void assertRayonInvalide(double rayon) {

        assertEquals(
                400,
                statutPour(LATITUDE_REF, LONGITUDE_REF, rayon)
        );
    }

    private int statutPour(
            double latitude,
            double longitude,
            double rayon
    ) {

        ResponseStatusException erreur = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        1L,
                        latitude,
                        longitude,
                        rayon
                )
        );

        return erreur.getStatusCode().value();
    }

    @Test
    void conserverLesRefusDeLieux() {
        var nonAuthentifie = erreurFeign(401);
        var interdit = erreurFeign(403);
        when(lieuClient.lister()).thenThrow(nonAuthentifie, interdit);
        assertEquals(401, statutPour(LATITUDE_REF, LONGITUDE_REF, 2));
        assertEquals(403, statutPour(LATITUDE_REF, LONGITUDE_REF, 2));
    }

    @Test
    void aDistanceEgalePrefererLaPlaceALaStation() {
        when(lieuClient.lister()).thenReturn(List.of(
                lieu(1L, "Station", LATITUDE_REF, "STATION_SERVICE"),
                lieu(2L, "Place", LATITUDE_REF, "PLACE_PUBLIQUE")));
        var points = service.recommander(1L, LATITUDE_REF, LONGITUDE_REF, 2);
        assertEquals("Place", points.get(0).nom());
        assertTrue(points.get(0).recommande());
    }

    // TEST 9 : microservice distant indisponible
    @Test
    void microserviceDistantIndisponibleRenvoie503SansListeVideSilencieuse() {

        FeignException erreurSimulee = erreurFeign(503);

        when(lieuClient.lister()).thenThrow(erreurSimulee);

        ResponseStatusException erreur = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        1L,
                        LATITUDE_REF,
                        LONGITUDE_REF,
                        2.0
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                erreur.getStatusCode().value()
        );
    }

    // TEST 10 : réponse distante incompatible
    @Test
    void reponseDistanteIncompatibleRenvoie502() {

        FeignException erreurSimulee = erreurFeign(400);

        when(lieuClient.lister()).thenThrow(erreurSimulee);

        ResponseStatusException erreur = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        1L,
                        LATITUDE_REF,
                        LONGITUDE_REF,
                        2.0
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY.value(),
                erreur.getStatusCode().value()
        );
    }

    // Simulation des erreurs Feign pour les tests unitaires
    private FeignException erreurFeign(int statut) {

        FeignException erreur = mock(FeignException.class);

        when(erreur.status()).thenReturn(statut);

        return erreur;
    }
}
