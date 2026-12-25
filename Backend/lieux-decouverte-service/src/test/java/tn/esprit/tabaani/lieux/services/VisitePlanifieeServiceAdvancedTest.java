package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.dto.VisitePlanifieeResponse;
import tn.esprit.tabaani.lieux.entities.*;
import tn.esprit.tabaani.lieux.repositories.*;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class VisitePlanifieeServiceAdvancedTest {

    @Mock
    private VisitePlanifieeRepository visiteRepository;

    @Mock
    private TrajetAnnuleRepository trajetAnnuleRepository;

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private VerrouTrajetService verrouTrajetService;

    @InjectMocks
    private VisitePlanifieeService service;

    private Lieu lieu;
    private VisitePlanifiee visite;
    private TrajetAnnuleEvent event;

    private LocalDateTime debut;
    private LocalDateTime fin;
    private LocalDateTime publication;

    @BeforeEach
    void setUp() {

        debut = LocalDateTime.of(2027, 5, 10, 9, 0);
        fin = debut.plusHours(2);

        publication = LocalDateTime.of(
                2026, 12, 25, 10, 0
        );

        lieu = new Lieu();
        lieu.setId(2L);
        lieu.setNom("Musée du Bardo");

        visite = new VisitePlanifiee();
        visite.setId(100L);
        visite.setLieu(lieu);
        visite.setVoyageId(10L);
        visite.setEtapeId(20L);
        visite.setDateDebut(debut);
        visite.setDateFin(fin);
        visite.setTrajetIds(
                new HashSet<>(Set.of(50L, 51L))
        );
        visite.setStatutTransport(
                StatutTransport.CONFIRME
        );

        event = new TrajetAnnuleEvent(
                "f7-advanced-001",
                "TRAJET_ANNULE",
                50L,
                "Annulation conducteur",
                publication
        );
    }

    // ==========================================
    // 1. Lieu ID null
    // ==========================================

    @Test
    void doitRefuserLieuIdNull() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        null, 10L, 20L,
                        debut, fin, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 2. Voyage ID invalide
    // ==========================================

    @Test
    void doitRefuserVoyageIdInvalide() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, -1L, 20L,
                        debut, fin, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 3. Etape ID invalide
    // ==========================================

    @Test
    void doitRefuserEtapeIdInvalide() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 0L,
                        debut, fin, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 4. Date de debut null
    // ==========================================

    @Test
    void doitRefuserDateDebutNull() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        null, fin, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 5. Date de fin null
    // ==========================================

    @Test
    void doitRefuserDateFinNull() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, null, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 6. Dates identiques
    // ==========================================

    @Test
    void doitRefuserDatesIdentiques() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, debut, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 7. Date de fin avant le debut
    // ==========================================

    @Test
    void doitRefuserDatesInversees() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        fin, debut, Set.of(50L)
                )
        );
    }

    // ==========================================
    // 8. Collection de trajets null
    // ==========================================

    @Test
    void doitRefuserTrajetsNull() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, fin, null
                )
        );
    }

    // ==========================================
    // 9. Collection de trajets vide
    // ==========================================

    @Test
    void doitRefuserTrajetsVides() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, fin, Set.of()
                )
        );
    }

    // ==========================================
    // 10. Collection contenant un trajet null
    // ==========================================

    @Test
    void doitRefuserTrajetNullDansCollection() {

        Set<Long> trajets = new HashSet<>();

        trajets.add(50L);
        trajets.add(null);

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, fin, trajets
                )
        );
    }

    // ==========================================
    // 11. Collection contenant un trajet negatif
    // ==========================================

    @Test
    void doitRefuserTrajetNegatif() {

        verifierBadRequest(() ->
                service.confirmerVisite(
                        2L, 10L, 20L,
                        debut, fin, Set.of(50L, -1L)
                )
        );
    }

    // ==========================================
    // 12. Evenement null
    // ==========================================

    @Test
    void doitRefuserEvenementNull() {

        verifierEvenementInvalide(null);
    }

    // ==========================================
    // 13. EventId null
    // ==========================================

    @Test
    void doitRefuserEventIdNull() {

        verifierEvenementInvalide(
                new TrajetAnnuleEvent(
                        null,
                        "TRAJET_ANNULE",
                        50L,
                        "Test",
                        publication
                )
        );
    }

    // ==========================================
    // 14. EventId vide
    // ==========================================

    @Test
    void doitRefuserEventIdVide() {

        verifierEvenementInvalide(
                new TrajetAnnuleEvent(
                        "   ",
                        "TRAJET_ANNULE",
                        50L,
                        "Test",
                        publication
                )
        );
    }

    // ==========================================
    // 15. Date de publication absente
    // ==========================================

    @Test
    void doitRefuserDatePublicationNull() {

        verifierEvenementInvalide(
                new TrajetAnnuleEvent(
                        "event-001",
                        "TRAJET_ANNULE",
                        50L,
                        "Test",
                        null
                )
        );
    }

    // ==========================================
    // 16. Verifier les donnees de l'annulation
    // ==========================================

    @Test
    void doitEnregistrerToutesLesDonneesAnnulation() {

        when(visiteRepository
                .findByTrajetIdForUpdate(50L))
                .thenReturn(List.of());

        assertEquals(
                0,
                service.traiterTrajetAnnule(event)
        );

        ArgumentCaptor<TrajetAnnule> captor =
                ArgumentCaptor.forClass(
                        TrajetAnnule.class
                );

        verify(trajetAnnuleRepository)
                .save(captor.capture());

        TrajetAnnule annulation = captor.getValue();

        assertEquals(
                event.trajetId(),
                annulation.getTrajetId()
        );

        assertEquals(
                event.eventId(),
                annulation.getEventId()
        );

        assertEquals(
                event.motif(),
                annulation.getMotif()
        );

        assertEquals(
                event.datePublication(),
                annulation.getDatePublication()
        );
    }

    // ==========================================
    // 17. Deux trajets annules pour une visite
    // ==========================================

    @Test
    void doitGererDeuxAnnulationsPourUneVisite() {

        TrajetAnnuleEvent secondEvent =
                new TrajetAnnuleEvent(
                        "f7-advanced-002",
                        "TRAJET_ANNULE",
                        51L,
                        "Deuxieme annulation",
                        publication.plusMinutes(1)
                );

        when(visiteRepository
                .findByTrajetIdForUpdate(50L))
                .thenReturn(List.of(visite));

        when(visiteRepository
                .findByTrajetIdForUpdate(51L))
                .thenReturn(List.of(visite));

        assertEquals(
                1,
                service.traiterTrajetAnnule(event)
        );

        assertEquals(
                0,
                service.traiterTrajetAnnule(secondEvent)
        );

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.getStatutTransport()
        );

        assertEquals(lieu, visite.getLieu());
        assertEquals(debut, visite.getDateDebut());
        assertEquals(fin, visite.getDateFin());

        assertEquals(
                Set.of(50L, 51L),
                visite.getTrajetIds()
        );

        verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        verify(verrouTrajetService)
                .verrouillerTrajet(51L);

        verify(trajetAnnuleRepository, times(2))
                .save(any(TrajetAnnule.class));
    }

    // ==========================================
    // 18. Erreur technique pendant le verrouillage
    // ==========================================

    @Test
    void doitPropagerErreurTechniqueVerrouillage() {

        doThrow(
                new DataAccessResourceFailureException(
                        "PostgreSQL indisponible"
                )
        ).when(verrouTrajetService)
                .verrouillerTrajet(50L);

        assertThrows(
                DataAccessResourceFailureException.class,
                () -> service.traiterTrajetAnnule(event)
        );

        verifyNoInteractions(
                trajetAnnuleRepository,
                visiteRepository
        );
    }

    // ==========================================
    // 19. Conversion complete vers DTO
    // ==========================================

    @Test
    void doitRetournerDtoComplet() {

        when(visiteRepository.findById(100L))
                .thenReturn(Optional.of(visite));

        VisitePlanifieeResponse resultat =
                service.consulterVisite(100L);

        assertAll(
                () -> assertEquals(
                        100L, resultat.id()
                ),
                () -> assertEquals(
                        2L, resultat.lieuId()
                ),
                () -> assertEquals(
                        10L, resultat.voyageId()
                ),
                () -> assertEquals(
                        20L, resultat.etapeId()
                ),
                () -> assertEquals(
                        debut, resultat.dateDebut()
                ),
                () -> assertEquals(
                        fin, resultat.dateFin()
                ),
                () -> assertEquals(
                        Set.of(50L, 51L),
                        resultat.trajetIds()
                ),
                () -> assertEquals(
                        StatutTransport.CONFIRME,
                        resultat.statutTransport()
                )
        );

        // Le DTO ne doit pas permettre de modifier
        // directement les trajets de l'entite.

        assertThrows(
                UnsupportedOperationException.class,
                () -> resultat.trajetIds().add(99L)
        );

        assertEquals(
                Set.of(50L, 51L),
                visite.getTrajetIds()
        );
    }

    // ==========================================
    // 20. Consultation d'une visite inexistante
    // ==========================================

    @Test
    void doitRefuserVisiteInexistante() {

        when(visiteRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.consulterVisite(999L)
                );

        assertEquals(
                404,
                exception.getStatusCode().value()
        );

        verifyNoInteractions(
                verrouTrajetService,
                trajetAnnuleRepository,
                lieuRepository
        );
    }

    // ==========================================
    // Methodes utilitaires de verification
    // ==========================================

    private void verifierBadRequest(Runnable action) {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        action::run
                );

        assertEquals(
                400,
                exception.getStatusCode().value()
        );

        verifyNoInteractions(
                lieuRepository,
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );
    }

    private void verifierEvenementInvalide(
            TrajetAnnuleEvent evenement
    ) {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterTrajetAnnule(
                        evenement
                )
        );

        verifyNoInteractions(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository,
                lieuRepository
        );
    }

    @Test
    void doitRefuserCollisionEventId() {
        when(trajetAnnuleRepository.findByEventId(event.eventId()))
                .thenReturn(Optional.of(new TrajetAnnule(
                        80L, event.eventId(), event.motif(), publication)));
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.traiterTrajetAnnule(event));
        assertTrue(exception.getMessage().contains("Collision EventId"));
        verify(trajetAnnuleRepository, never()).save(any(TrajetAnnule.class));
        verify(trajetAnnuleRepository, never()).existsById(anyLong());
        verifyNoInteractions(visiteRepository);
    }

    @Test
    void doitConserverVisiteLorsCollision() {
        when(trajetAnnuleRepository.findByEventId(event.eventId()))
                .thenReturn(Optional.of(new TrajetAnnule(
                        80L, event.eventId(), event.motif(), publication)));
        assertThrows(IllegalArgumentException.class,
                () -> service.traiterTrajetAnnule(event));
        assertEquals(StatutTransport.CONFIRME, visite.getStatutTransport());
        assertEquals(lieu, visite.getLieu());
        assertEquals(debut, visite.getDateDebut());
        assertEquals(fin, visite.getDateFin());
        assertEquals(Set.of(50L, 51L), visite.getTrajetIds());
        verifyNoInteractions(visiteRepository);
    }

    @Test
    void doitVerrouillerEvenementAvantTrajet() {
        assertEquals(0, service.traiterTrajetAnnule(event));
        var ordre = inOrder(verrouTrajetService, trajetAnnuleRepository);
        ordre.verify(verrouTrajetService).verrouillerEvenement(event.eventId());
        ordre.verify(verrouTrajetService).verrouillerTrajet(50L);
        ordre.verify(trajetAnnuleRepository).findByEventId(event.eventId());
        ordre.verify(trajetAnnuleRepository).existsById(50L);
        ordre.verify(trajetAnnuleRepository).save(any(TrajetAnnule.class));
    }

    @Test
    void doitPropagerErreurVerrouEvenement() {
        doThrow(new DataAccessResourceFailureException("PostgreSQL indisponible"))
                .when(verrouTrajetService).verrouillerEvenement(event.eventId());
        assertThrows(DataAccessResourceFailureException.class,
                () -> service.traiterTrajetAnnule(event));
        verify(verrouTrajetService, never()).verrouillerTrajet(anyLong());
        verifyNoInteractions(trajetAnnuleRepository, visiteRepository);
    }
}
