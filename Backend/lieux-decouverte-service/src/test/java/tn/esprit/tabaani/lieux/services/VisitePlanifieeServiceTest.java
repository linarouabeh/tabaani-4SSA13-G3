package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.StatutTransport;
import tn.esprit.tabaani.lieux.entities.TrajetAnnule;
import tn.esprit.tabaani.lieux.entities.VisitePlanifiee;

import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.repositories.TrajetAnnuleRepository;
import tn.esprit.tabaani.lieux.repositories.VisitePlanifieeRepository;

import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class VisitePlanifieeServiceTest {

    @Mock
    private VisitePlanifieeRepository visiteRepository;

    @Mock
    private TrajetAnnuleRepository trajetAnnuleRepository;

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private VerrouTrajetService verrouTrajetService;

    @InjectMocks
    private VisitePlanifieeService visiteService;

    private Lieu lieu;
    private VisitePlanifiee visite;
    private TrajetAnnuleEvent event;

    private LocalDateTime dateDebut;
    private LocalDateTime dateFin;

    @BeforeEach
    void setUp() {

        lieu = new Lieu();
        lieu.setId(2L);
        lieu.setNom("Musée du Bardo");

        dateDebut = LocalDateTime.of(
                2027, 1, 10, 14, 0
        );

        dateFin = dateDebut.plusHours(2);

        visite = new VisitePlanifiee();
        visite.setLieu(lieu);
        visite.setVoyageId(10L);
        visite.setEtapeId(20L);
        visite.setDateDebut(dateDebut);
        visite.setDateFin(dateFin);
        visite.setTrajetIds(
                new HashSet<>(Set.of(50L, 51L))
        );
        visite.setStatutTransport(
                StatutTransport.CONFIRME
        );

        event = new TrajetAnnuleEvent(
                "f7-event-001",
                "TRAJET_ANNULE",
                50L,
                "Annulation par le conducteur",
                LocalDateTime.of(
                        2026, 12, 24, 10, 0
                )
        );
    }

    // ==========================================
    // TEST 1 - Confirmation d'une visite
    // ==========================================

    @Test
    void doitConfirmerVisite() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(visiteRepository.save(
                any(VisitePlanifiee.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        VisitePlanifiee resultat =
                visiteService.confirmerVisite(
                        2L,
                        10L,
                        20L,
                        dateDebut,
                        dateFin,
                        Set.of(50L, 51L)
                );

        assertEquals(
                StatutTransport.CONFIRME,
                resultat.getStatutTransport()
        );

        assertEquals(lieu, resultat.getLieu());

        assertEquals(
                Set.of(50L, 51L),
                resultat.getTrajetIds()
        );

        assertEquals(10L, resultat.getVoyageId());
        assertEquals(20L, resultat.getEtapeId());
        assertEquals(dateDebut, resultat.getDateDebut());
        assertEquals(dateFin, resultat.getDateFin());

        InOrder ordre = inOrder(
                lieuRepository,
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );

        ordre.verify(lieuRepository)
                .findById(2L);

        ordre.verify(verrouTrajetService)
                .verrouillerTrajets(Set.of(50L, 51L));

        ordre.verify(trajetAnnuleRepository, times(2))
                .existsById(anyLong());

        ordre.verify(visiteRepository)
                .save(any(VisitePlanifiee.class));

        verify(trajetAnnuleRepository)
                .existsById(50L);

        verify(trajetAnnuleRepository)
                .existsById(51L);
    }

    // ==========================================
    // TEST 2 - Trajet déjà annulé
    // ==========================================

    @Test
    void doitMarquerNouvelleVisiteARevoir() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(trajetAnnuleRepository.existsById(50L))
                .thenReturn(true);

        when(visiteRepository.save(
                any(VisitePlanifiee.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        VisitePlanifiee resultat =
                visiteService.confirmerVisite(
                        2L,
                        10L,
                        20L,
                        dateDebut,
                        dateFin,
                        Set.of(50L)
                );

        assertEquals(
                StatutTransport.A_REVOIR,
                resultat.getStatutTransport()
        );

        InOrder ordre = inOrder(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );

        ordre.verify(verrouTrajetService)
                .verrouillerTrajets(Set.of(50L));

        ordre.verify(trajetAnnuleRepository)
                .existsById(50L);

        ordre.verify(visiteRepository)
                .save(any(VisitePlanifiee.class));
    }

    // ==========================================
    // TEST 3 - Annulation d'un trajet
    // ==========================================

    @Test
    void doitMarquerVisiteARevoir() {

        when(visiteRepository.findByTrajetIdForUpdate(50L))
                .thenReturn(List.of(visite));

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(1, resultat);

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.getStatutTransport()
        );

        InOrder ordre = inOrder(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );

        ordre.verify(verrouTrajetService)
                .verrouillerEvenement(event.eventId());

        ordre.verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        ordre.verify(trajetAnnuleRepository)
                .findByEventId(event.eventId());

        ordre.verify(trajetAnnuleRepository)
                .existsById(50L);

        ordre.verify(trajetAnnuleRepository)
                .save(any(TrajetAnnule.class));

        ordre.verify(visiteRepository)
                .findByTrajetIdForUpdate(50L);

        verify(visiteRepository, never())
                .saveAll(anyList());
    }

    // ==========================================
    // TEST 4 - Conservation du programme
    // ==========================================

    @Test
    void doitConserverLieuEtCreneau() {

        when(visiteRepository.findByTrajetIdForUpdate(50L))
                .thenReturn(List.of(visite));

        visiteService.traiterTrajetAnnule(event);

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.getStatutTransport()
        );

        assertEquals(lieu, visite.getLieu());
        assertEquals(10L, visite.getVoyageId());
        assertEquals(20L, visite.getEtapeId());
        assertEquals(dateDebut, visite.getDateDebut());
        assertEquals(dateFin, visite.getDateFin());

        assertEquals(
                Set.of(50L, 51L),
                visite.getTrajetIds()
        );

        verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        verify(visiteRepository)
                .findByTrajetIdForUpdate(50L);
    }

    // ==========================================
    // TEST 5 - Événement dupliqué
    // ==========================================

    @Test
    void doitIgnorerEvenementDuplique() {

        when(trajetAnnuleRepository.findByEventId(
                event.eventId()
        )).thenReturn(Optional.of(new TrajetAnnule(
                event.trajetId(), event.eventId(),
                event.motif(), event.datePublication()
        )));

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(0, resultat);

        InOrder ordre = inOrder(
                verrouTrajetService,
                trajetAnnuleRepository
        );

        ordre.verify(verrouTrajetService)
                .verrouillerEvenement(event.eventId());

        ordre.verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        ordre.verify(trajetAnnuleRepository)
                .findByEventId(event.eventId());

        verify(trajetAnnuleRepository, never())
                .existsById(anyLong());

        verify(trajetAnnuleRepository, never())
                .save(any(TrajetAnnule.class));

        verifyNoInteractions(visiteRepository);
    }

    // ==========================================
    // TEST 6 - Trajet déjà annulé
    // avec un nouvel eventId
    // ==========================================

    @Test
    void doitIgnorerTrajetDejaAnnule() {

        when(trajetAnnuleRepository.existsById(50L))
                .thenReturn(true);

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(0, resultat);

        InOrder ordre = inOrder(
                verrouTrajetService,
                trajetAnnuleRepository
        );

        ordre.verify(verrouTrajetService)
                .verrouillerEvenement(event.eventId());

        ordre.verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        ordre.verify(trajetAnnuleRepository)
                .findByEventId(event.eventId());

        ordre.verify(trajetAnnuleRepository)
                .existsById(50L);

        verify(trajetAnnuleRepository, never())
                .save(any(TrajetAnnule.class));

        verifyNoInteractions(visiteRepository);
    }

    // ==========================================
    // TEST 7 - Aucune visite concernée
    // ==========================================

    @Test
    void doitEnregistrerAnnulationSansVisite() {

        when(visiteRepository.findByTrajetIdForUpdate(50L))
                .thenReturn(List.of());

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(0, resultat);

        verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        verify(trajetAnnuleRepository)
                .save(any(TrajetAnnule.class));

        verify(visiteRepository)
                .findByTrajetIdForUpdate(50L);

        verify(visiteRepository, never())
                .saveAll(anyList());
    }

    // ==========================================
    // TEST 8 - Visite déjà à revoir
    // ==========================================

    @Test
    void doitConserverVisiteDejaARevoir() {

        visite.setStatutTransport(
                StatutTransport.A_REVOIR
        );

        when(visiteRepository.findByTrajetIdForUpdate(50L))
                .thenReturn(List.of(visite));

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(0, resultat);

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.getStatutTransport()
        );

        verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        verify(trajetAnnuleRepository)
                .save(any(TrajetAnnule.class));

        verify(visiteRepository)
                .findByTrajetIdForUpdate(50L);
    }

    // ==========================================
    // TEST 9 - Type d'événement invalide
    // ==========================================

    @Test
    void doitRefuserTypeEvenementInvalide() {

        TrajetAnnuleEvent eventInvalide =
                new TrajetAnnuleEvent(
                        "event-invalide",
                        "PHOTO_SIGNALEE",
                        50L,
                        "Type incorrect",
                        LocalDateTime.now()
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> visiteService
                        .traiterTrajetAnnule(eventInvalide)
        );

        verifyNoInteractions(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );
    }

    // ==========================================
    // TEST 10 - Trajet ID invalide
    // ==========================================

    @Test
    void doitRefuserTrajetIdInvalide() {

        TrajetAnnuleEvent eventInvalide =
                new TrajetAnnuleEvent(
                        "event-invalide",
                        "TRAJET_ANNULE",
                        -1L,
                        "Identifiant incorrect",
                        LocalDateTime.now()
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> visiteService
                        .traiterTrajetAnnule(eventInvalide)
        );

        verifyNoInteractions(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );
    }

    // ==========================================
    // TEST 11 - Lieu inexistant
    // ==========================================

    @Test
    void doitRefuserLieuInexistant() {

        when(lieuRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> visiteService.confirmerVisite(
                                999L,
                                10L,
                                20L,
                                dateDebut,
                                dateFin,
                                Set.of(50L)
                        )
                );

        assertEquals(
                404,
                exception.getStatusCode().value()
        );

        verifyNoInteractions(
                verrouTrajetService,
                trajetAnnuleRepository,
                visiteRepository
        );
    }

    // ==========================================
    // TEST 12 - Plusieurs visites concernées
    // ==========================================

    @Test
    void doitModifierToutesLesVisitesConcernees() {

        VisitePlanifiee deuxiemeVisite =
                new VisitePlanifiee();

        deuxiemeVisite.setLieu(lieu);
        deuxiemeVisite.setVoyageId(11L);
        deuxiemeVisite.setEtapeId(21L);
        deuxiemeVisite.setDateDebut(dateDebut);
        deuxiemeVisite.setDateFin(dateFin);

        deuxiemeVisite.setTrajetIds(
                new HashSet<>(Set.of(50L, 52L))
        );

        deuxiemeVisite.setStatutTransport(
                StatutTransport.CONFIRME
        );

        when(visiteRepository.findByTrajetIdForUpdate(50L))
                .thenReturn(
                        List.of(visite, deuxiemeVisite)
                );

        int resultat =
                visiteService.traiterTrajetAnnule(event);

        assertEquals(2, resultat);

        assertEquals(
                StatutTransport.A_REVOIR,
                visite.getStatutTransport()
        );

        assertEquals(
                StatutTransport.A_REVOIR,
                deuxiemeVisite.getStatutTransport()
        );

        assertEquals(lieu, deuxiemeVisite.getLieu());

        assertEquals(
                dateDebut,
                deuxiemeVisite.getDateDebut()
        );

        assertEquals(
                dateFin,
                deuxiemeVisite.getDateFin()
        );

        assertEquals(
                Set.of(50L, 52L),
                deuxiemeVisite.getTrajetIds()
        );

        verify(verrouTrajetService)
                .verrouillerTrajet(50L);

        verify(trajetAnnuleRepository, times(1))
                .save(any(TrajetAnnule.class));

        verify(visiteRepository)
                .findByTrajetIdForUpdate(50L);

        verify(visiteRepository, never())
                .saveAll(anyList());
    }
}
