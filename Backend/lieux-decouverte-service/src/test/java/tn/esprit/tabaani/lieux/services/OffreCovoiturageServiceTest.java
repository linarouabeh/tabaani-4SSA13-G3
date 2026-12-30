
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;
import tn.esprit.tabaani.lieux.entities.EvenementTrajetTraite;
import tn.esprit.tabaani.lieux.repositories.OffreCovoiturageRepository;
import tn.esprit.tabaani.lieux.repositories.EvenementTrajetTraiteRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut.*;
import static tn.esprit.tabaani.lieux.services.OffreCovoiturageService.ResultatTraitement.*;

class OffreCovoiturageServiceTest {

    private OffreCovoiturageRepository offreRepository;
    private EvenementTrajetTraiteRepository evenementRepository;
    private TrajetEventValidator validator;
    private VerrouA1Service verrouService;

    private OffreCovoiturageService service;

    private static final LocalDateTime DEPART =
            LocalDateTime.of(2030, 6, 15, 8, 0);

    private static final LocalDateTime ARRIVEE =
            DEPART.plusHours(3);

    private static final LocalDateTime DEPART_MIN =
            DEPART.minusHours(1);

    private static final LocalDateTime ARRIVEE_MAX =
            ARRIVEE.plusHours(1);

    private static final BigDecimal BUDGET =
            new BigDecimal("100.00");

    @BeforeEach
    void initialiser() {

        offreRepository =
                mock(OffreCovoiturageRepository.class);

        evenementRepository =
                mock(EvenementTrajetTraiteRepository.class);

        validator = mock(TrajetEventValidator.class);

        verrouService = mock(VerrouA1Service.class);

        service = new OffreCovoiturageService(
                offreRepository,
                evenementRepository,
                validator,
                verrouService
        );
    }

    private TrajetEvent evenement(
            UUID eventId,
            Long trajetId,
            Long version,
            TrajetEvent.Type type,
            TrajetEvent.Statut statut,
            int places,
            String prix,
            boolean disponible,
            String motif
    ) {

        return new TrajetEvent(
                eventId,
                type,
                trajetId,
                "Tunis",
                "Tabarka",
                DEPART,
                ARRIVEE,
                places,
                new BigDecimal(prix),
                statut,
                disponible,
                motif,
                Instant.now(),
                1,
                version
        );
    }

    private TrajetEvent creation(
            Long trajetId,
            Long version
    ) {

        return evenement(
                UUID.randomUUID(),
                trajetId,
                version,
                TRAJET_CREE,
                PROGRAMME,
                4,
                "25.00",
                true,
                null
        );
    }

    private OffreCovoiturage offre(
            Long trajetId,
            String prix
    ) {

        return new OffreCovoiturage(evenement(
                UUID.randomUUID(),
                trajetId,
                127L,
                TRAJET_CREE,
                PROGRAMME,
                5,
                prix,
                true,
                null
        ));
    }

    private void preparerRecherche(
            List<OffreCovoiturage> offres
    ) {

        when(offreRepository.rechercherOffresDisponibles(
                anyString(),
                anyString(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(PROGRAMME)
        )).thenReturn(offres);
    }

    private List<OffreCovoiturage> rechercher(
            BigDecimal budget
    ) {

        return service.rechercherOffres(
                "Tunis",
                "Tabarka",
                3,
                DEPART_MIN,
                ARRIVEE_MAX,
                budget
        );
    }

    private void verifierHistorique(
            TrajetEvent event,
            boolean applique
    ) {

        ArgumentCaptor<EvenementTrajetTraite> captor =
                ArgumentCaptor.forClass(
                        EvenementTrajetTraite.class
                );

        verify(evenementRepository).save(captor.capture());

        EvenementTrajetTraite historique =
                captor.getValue();

        assertAll(
                () -> assertEquals(
                        event.eventId(),
                        historique.getEventId()
                ),
                () -> assertEquals(
                        event.trajetId(),
                        historique.getTrajetId()
                ),
                () -> assertEquals(
                        event.version(),
                        historique.getVersionEvenement()
                ),
                () -> assertEquals(
                        event.eventType(),
                        historique.getEventType()
                ),
                () -> assertEquals(
                        applique,
                        historique.isApplique()
                ),
                () -> assertNotNull(
                        historique.getDateTraitement()
                )
        );
    }

    // ==========================================
    // Creation et modification
    // ==========================================

    @Test
    void creationNouvelleOffre() {

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        ArgumentCaptor<OffreCovoiturage> captor =
                ArgumentCaptor.forClass(
                        OffreCovoiturage.class
                );

        verify(offreRepository).save(captor.capture());

        OffreCovoiturage offre = captor.getValue();

        assertAll(
                () -> assertEquals(42L, offre.getTrajetId()),
                () -> assertEquals(127L, offre.getDerniereVersion()),
                () -> assertEquals(4, offre.getPlacesDisponibles()),
                () -> assertTrue(offre.isOffreDisponible())
        );

        verifierHistorique(event, true);
    }

    @Test
    void modificationOffreExistante() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 128L,
                TRAJET_MODIFIE, PROGRAMME,
                5, "30.00", true, null
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(5, offre.getPlacesDisponibles());

        assertEquals(
                new BigDecimal("30.00"),
                offre.getPrixParPlace()
        );

        assertEquals(128L, offre.getDerniereVersion());

        verify(offreRepository).save(same(offre));

        verifierHistorique(event, true);
    }

    @Test
    void modificationRecueAvantCreation() {

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 130L,
                TRAJET_MODIFIE, PROGRAMME,
                6, "20.00", true, null
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        verify(offreRepository).save(
                argThat(o ->
                        o.getDerniereVersion().equals(130L)
                                && o.getPlacesDisponibles() == 6
                )
        );

        verifierHistorique(event, true);
    }

    @Test
    void sautDeVersionAccepte() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = creation(42L, 250L);

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(250L, offre.getDerniereVersion());

        verifierHistorique(event, true);
    }

    // ==========================================
    // Disponibilite
    // ==========================================

    @Test
    void diminutionDesPlaces() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                2, "25.00", true, null
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertEquals(2, offre.getPlacesDisponibles());
        assertTrue(offre.isOffreDisponible());

        verifierHistorique(event, true);
    }

    @Test
    void trajetCompletMasque() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 128L,
                DISPONIBILITE_MODIFIEE, COMPLET,
                0, "25.00", false, "COMPLET"
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertFalse(offre.isOffreDisponible());
        assertEquals(0, offre.getPlacesDisponibles());
        assertEquals(COMPLET, offre.getStatut());

        verifierHistorique(event, true);
    }

    @Test
    void trajetCompletRedevenuDisponible() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        UUID.randomUUID(), 42L, 127L,
                        DISPONIBILITE_MODIFIEE, COMPLET,
                        0, "25.00", false, "COMPLET"
                ));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 128L,
                DISPONIBILITE_MODIFIEE, PROGRAMME,
                3, "25.00", true, null
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertTrue(offre.isOffreDisponible());
        assertEquals(3, offre.getPlacesDisponibles());
        assertNull(offre.getMotifIndisponibilite());

        verifierHistorique(event, true);
    }

    // ==========================================
    // Annulation et suppression
    // ==========================================

    @Test
    void annulationOffreExistante() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 128L,
                TRAJET_ANNULE, ANNULE,
                4, "25.00", false, "ANNULE"
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertFalse(offre.isOffreDisponible());
        assertEquals(ANNULE, offre.getStatut());

        verifierHistorique(event, true);
    }

    @Test
    void suppressionConserveOffreEtVersion() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 130L,
                TRAJET_SUPPRIME, PROGRAMME,
                4, "25.00", false, "SUPPRIME"
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        assertTrue(offre.isSupprime());
        assertFalse(offre.isOffreDisponible());
        assertEquals(130L, offre.getDerniereVersion());

        verify(offreRepository).save(same(offre));

        verify(offreRepository, never())
                .deleteById(anyLong());

        verifierHistorique(event, true);
    }

    @Test
    void suppressionTrajetInconnu() {

        TrajetEvent event = evenement(
                UUID.randomUUID(), 42L, 150L,
                TRAJET_SUPPRIME, PROGRAMME,
                4, "25.00", false, "SUPPRIME"
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(event)
        );

        verify(offreRepository).save(
                argThat(o ->
                        o.isSupprime()
                                && !o.isOffreDisponible()
                                && o.getDerniereVersion().equals(150L)
                )
        );

        verifierHistorique(event, true);
    }

    // ==========================================
    // Idempotence
    // ==========================================

    @Test
    void doublonExactIgnore() {

        TrajetEvent event = creation(42L, 127L);

        when(evenementRepository.findById(event.eventId()))
                .thenReturn(Optional.of(
                        new EvenementTrajetTraite(event, true)
                ));

        assertEquals(
                DOUBLON_IGNORE,
                service.traiterEvenement(event)
        );

        verifyNoInteractions(offreRepository);

        verify(evenementRepository, never())
                .save(any(EvenementTrajetTraite.class));
    }

    @Test
    void doublonAncienEvenementIgnore() {

        TrajetEvent event = creation(42L, 100L);

        when(evenementRepository.findById(event.eventId()))
                .thenReturn(Optional.of(
                        new EvenementTrajetTraite(event, false)
                ));

        assertEquals(
                DOUBLON_IGNORE,
                service.traiterEvenement(event)
        );

        verifyNoInteractions(offreRepository);

        verify(evenementRepository, never())
                .save(any(EvenementTrajetTraite.class));
    }

    @Test
    void collisionEventIdAutreTrajet() {

        TrajetEvent original = creation(42L, 127L);

        TrajetEvent collision = evenement(
                original.eventId(), 99L, 127L,
                TRAJET_CREE, PROGRAMME,
                4, "25.00", true, null
        );

        when(evenementRepository.findById(original.eventId()))
                .thenReturn(Optional.of(
                        new EvenementTrajetTraite(original, true)
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(collision)
        );

        verifyNoInteractions(offreRepository);

        verify(evenementRepository, never())
                .save(any(EvenementTrajetTraite.class));
    }

    @Test
    void collisionEventIdAutreVersion() {

        TrajetEvent original = creation(42L, 127L);

        TrajetEvent collision = evenement(
                original.eventId(), 42L, 128L,
                TRAJET_CREE, PROGRAMME,
                4, "25.00", true, null
        );

        when(evenementRepository.findById(original.eventId()))
                .thenReturn(Optional.of(
                        new EvenementTrajetTraite(original, true)
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(collision)
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void collisionEventIdAutreType() {

        TrajetEvent original = creation(42L, 127L);

        TrajetEvent collision = evenement(
                original.eventId(), 42L, 127L,
                TRAJET_MODIFIE, PROGRAMME,
                4, "25.00", true, null
        );

        when(evenementRepository.findById(original.eventId()))
                .thenReturn(Optional.of(
                        new EvenementTrajetTraite(original, true)
                ));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(collision)
        );

        verifyNoInteractions(offreRepository);
    }

    // ==========================================
    // Versions metier
    // ==========================================

    @Test
    void ancienneVersionIgnoree() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 130L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(event)
        );

        assertEquals(130L, offre.getDerniereVersion());

        verify(offreRepository, never())
                .save(any(OffreCovoiturage.class));

        verifierHistorique(event, false);
    }

    @Test
    void versionIdentiqueIgnoree() {

        OffreCovoiturage offre =
                new OffreCovoiturage(creation(42L, 127L));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(event)
        );

        verify(offreRepository, never())
                .save(any(OffreCovoiturage.class));

        verifierHistorique(event, false);
    }

    @Test
    void ancienneCreationNeReactivePasAnnulation() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        UUID.randomUUID(), 42L, 150L,
                        TRAJET_ANNULE, ANNULE,
                        4, "25.00", false, "ANNULE"
                ));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(event)
        );

        assertFalse(offre.isOffreDisponible());
        assertEquals(ANNULE, offre.getStatut());

        verifierHistorique(event, false);
    }

    @Test
    void ancienneCreationNeReactivePasSuppression() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        UUID.randomUUID(), 42L, 150L,
                        TRAJET_SUPPRIME, PROGRAMME,
                        4, "25.00", false, "SUPPRIME"
                ));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        TrajetEvent event = creation(42L, 127L);

        assertEquals(
                VERSION_ANCIENNE_IGNOREE,
                service.traiterEvenement(event)
        );

        assertTrue(offre.isSupprime());
        assertFalse(offre.isOffreDisponible());

        verifierHistorique(event, false);
    }

    @Test
    void versionsTrajetsIndependantes() {

        TrajetEvent premier = creation(42L, 500L);
        TrajetEvent second = creation(99L, 100L);

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(premier)
        );

        assertEquals(
                APPLIQUE,
                service.traiterEvenement(second)
        );

        verify(offreRepository, times(2))
                .save(any(OffreCovoiturage.class));

        verify(evenementRepository, times(2))
                .save(any(EvenementTrajetTraite.class));
    }

    // ==========================================
    // Validation et verrouillage
    // ==========================================

    @Test
    void evenementInvalideAucunAccesBase() {

        TrajetEvent event = creation(42L, 127L);

        doThrow(new IllegalArgumentException(
                "Evenement invalide"
        )).when(validator).valider(event);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterEvenement(event)
        );

        verifyNoInteractions(
                verrouService,
                offreRepository,
                evenementRepository
        );
    }

    @Test
    void ordreValidationVerrousEtPersistance() {

        TrajetEvent event = creation(42L, 127L);

        service.traiterEvenement(event);

        InOrder ordre = inOrder(
                validator,
                verrouService,
                evenementRepository,
                offreRepository
        );

        ordre.verify(validator).valider(event);

        ordre.verify(verrouService)
                .verrouillerEvenement(event.eventId());

        ordre.verify(verrouService)
                .verrouillerTrajet(event.trajetId());

        ordre.verify(evenementRepository)
                .findById(event.eventId());

        ordre.verify(offreRepository)
                .findById(event.trajetId());

        ordre.verify(offreRepository)
                .save(any(OffreCovoiturage.class));

        ordre.verify(evenementRepository)
                .save(any(EvenementTrajetTraite.class));
    }

    @Test
    void echecVerrouAucunEnregistrement() {

        TrajetEvent event = creation(42L, 127L);

        doThrow(new IllegalStateException(
                "Verrou indisponible"
        )).when(verrouService)
                .verrouillerTrajet(42L);

        assertThrows(
                IllegalStateException.class,
                () -> service.traiterEvenement(event)
        );

        verifyNoInteractions(
                offreRepository,
                evenementRepository
        );
    }

    @Test
    void echecPersistanceOffrePropageException() {

        TrajetEvent event = creation(42L, 127L);

        when(offreRepository.save(any(OffreCovoiturage.class)))
                .thenThrow(new IllegalStateException(
                        "Base indisponible"
                ));

        assertThrows(
                IllegalStateException.class,
                () -> service.traiterEvenement(event)
        );

        verify(evenementRepository, never())
                .save(any(EvenementTrajetTraite.class));
    }

    @Test
    void echecHistoriquePropageException() {

        TrajetEvent event = creation(42L, 127L);

        when(evenementRepository.save(
                any(EvenementTrajetTraite.class)
        )).thenThrow(new IllegalStateException(
                "Historique indisponible"
        ));

        assertThrows(
                IllegalStateException.class,
                () -> service.traiterEvenement(event)
        );

        verify(offreRepository)
                .save(any(OffreCovoiturage.class));
    }

    // ==========================================
    // Recherche et budget
    // ==========================================

    @Test
    void rechercheSansOffres() {

        preparerRecherche(List.of());

        assertTrue(rechercher(BUDGET).isEmpty());
    }

    @Test
    void offreCompatibleRetournee() {

        OffreCovoiturage offre = offre(42L, "25.00");

        preparerRecherche(List.of(offre));

        assertEquals(
                List.of(offre),
                rechercher(BUDGET)
        );
    }

    @Test
    void offreTropChereExclue() {

        preparerRecherche(List.of(
                offre(42L, "40.00")
        ));

        assertTrue(rechercher(BUDGET).isEmpty());
    }

    @Test
    void budgetExactAccepte() {

        OffreCovoiturage offre = offre(42L, "30.00");

        preparerRecherche(List.of(offre));

        assertEquals(
                List.of(offre),
                rechercher(new BigDecimal("90.00"))
        );
    }

    @Test
    void budgetInferieurDUnCentimeRefuse() {

        preparerRecherche(List.of(
                offre(42L, "30.00")
        ));

        assertTrue(
                rechercher(
                        new BigDecimal("89.99")
                ).isEmpty()
        );
    }

    @Test
    void budgetZeroOffreGratuiteAcceptee() {

        OffreCovoiturage gratuite =
                offre(42L, "0.00");

        OffreCovoiturage payante =
                offre(43L, "10.00");

        preparerRecherche(List.of(gratuite, payante));

        assertEquals(
                List.of(gratuite),
                rechercher(BigDecimal.ZERO)
        );
    }

    @Test
    void filtrageConserveOrdreRepository() {

        OffreCovoiturage premiere =
                offre(42L, "10.00");

        OffreCovoiturage seconde =
                offre(43L, "25.00");

        OffreCovoiturage tropChere =
                offre(44L, "50.00");

        preparerRecherche(List.of(
                premiere,
                seconde,
                tropChere
        ));

        assertEquals(
                List.of(premiere, seconde),
                rechercher(BUDGET)
        );
    }

    @Test
    void criteresTransmisCorrectementAuRepository() {

        preparerRecherche(List.of());

        service.rechercherOffres(
                "  Tunis  ",
                "  Tabarka  ",
                3,
                DEPART_MIN,
                ARRIVEE_MAX,
                BUDGET
        );

        verify(offreRepository)
                .rechercherOffresDisponibles(
                        eq("Tunis"),
                        eq("Tabarka"),
                        eq(3),
                        any(LocalDateTime.class),
                        eq(DEPART_MIN),
                        eq(ARRIVEE_MAX),
                        eq(PROGRAMME)
                );
    }

    @Test
    void heureActuelleUtiliseFuseauTunisie() {

        preparerRecherche(List.of());

        java.time.ZoneId tunisie =
                java.time.ZoneId.of("Africa/Tunis");

        LocalDateTime avant =
                LocalDateTime.now(tunisie);

        rechercher(BUDGET);

        LocalDateTime apres =
                LocalDateTime.now(tunisie);

        ArgumentCaptor<LocalDateTime> captor =
                ArgumentCaptor.forClass(
                        LocalDateTime.class
                );

        verify(offreRepository)
                .rechercherOffresDisponibles(
                        eq("Tunis"),
                        eq("Tabarka"),
                        eq(3),
                        captor.capture(),
                        eq(DEPART_MIN),
                        eq(ARRIVEE_MAX),
                        eq(PROGRAMME)
                );

        LocalDateTime maintenant = captor.getValue();

        assertFalse(maintenant.isBefore(avant));
        assertFalse(maintenant.isAfter(apres));
    }

    // ==========================================
    // Validation recherche
    // ==========================================

    @Test
    void departNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        null, "Tabarka", 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void departVideRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        " ", "Tabarka", 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void departTropLongRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "A".repeat(256), "Tabarka", 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void destinationNullRefusee() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", null, 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void destinationVideRefusee() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "", 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void destinationTropLongueRefusee() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "A".repeat(256), 3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void nombrePersonnesNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", null,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void nombrePersonnesZeroRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", 0,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void nombrePersonnesNegatifRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", -3,
                        DEPART_MIN, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void departMinNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", 3,
                        null, ARRIVEE_MAX, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void arriveeMaxNullRefusee() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", 3,
                        DEPART_MIN, null, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void creneauInverseRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", 3,
                        ARRIVEE_MAX, DEPART_MIN, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void creneauDureeZeroRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.rechercherOffres(
                        "Tunis", "Tabarka", 3,
                        DEPART_MIN, DEPART_MIN, BUDGET
                )
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void budgetNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> rechercher(null)
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void budgetNegatifRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> rechercher(
                        new BigDecimal("-1.00")
                )
        );

        verifyNoInteractions(offreRepository);
    }

    // ==========================================
    // Consultation
    // ==========================================

    @Test
    void consultationOffreExistante() {

        OffreCovoiturage offre = offre(42L, "25.00");

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        assertEquals(
                Optional.of(offre),
                service.consulterOffre(42L)
        );
    }

    @Test
    void consultationOffreInconnue() {

        assertTrue(
                service.consulterOffre(999L).isEmpty()
        );
    }

    @Test
    void consultationOffreSupprimeePossible() {

        OffreCovoiturage offre =
                new OffreCovoiturage(evenement(
                        UUID.randomUUID(), 42L, 150L,
                        TRAJET_SUPPRIME, PROGRAMME,
                        4, "25.00", false, "SUPPRIME"
                ));

        when(offreRepository.findById(42L))
                .thenReturn(Optional.of(offre));

        assertTrue(
                service.consulterOffre(42L)
                        .orElseThrow()
                        .isSupprime()
        );
    }

    @Test
    void consultationIdNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.consulterOffre(null)
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void consultationIdZeroRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.consulterOffre(0L)
        );

        verifyNoInteractions(offreRepository);
    }

    @Test
    void consultationIdNegatifRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.consulterOffre(-1L)
        );

        verifyNoInteractions(offreRepository);
    }
}
