package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.PhotoSignaleeEvent;
import tn.esprit.tabaani.lieux.dto.DossierModerationResponse;

import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.DossierModeration;
import tn.esprit.tabaani.lieux.entities.SignalementPhoto;
import tn.esprit.tabaani.lieux.entities.StatutModeration;

import tn.esprit.tabaani.lieux.repositories.PhotoRepository;
import tn.esprit.tabaani.lieux.repositories.DossierModerationRepository;
import tn.esprit.tabaani.lieux.repositories.SignalementPhotoRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class ModerationPhotoServiceAvanceTest {

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private DossierModerationRepository dossierRepository;

    @Mock
    private SignalementPhotoRepository signalementRepository;

    @InjectMocks
    private ModerationPhotoService moderationService;

    private Photo photo;

    private PhotoSignaleeEvent event;

    private LocalDateTime date;

    @BeforeEach
    void setUp() {

        date = LocalDateTime.of(
                2026, 12, 24, 10, 0
        );

        Lieu lieu = new Lieu();
        lieu.setId(2L);

        photo = new Photo();
        photo.setId(1L);
        photo.setLieu(lieu);
        photo.setUrl("https://example.com/photo.jpg");

        event = new PhotoSignaleeEvent(
                "event-f5-avance-001",
                "PHOTO_SIGNALEE",
                301L,
                1L,
                "Signalement avancé",
                date
        );
    }

    private PhotoSignaleeEvent creerEvenement(
            String eventId,
            String motif
    ) {

        return new PhotoSignaleeEvent(
                eventId,
                "PHOTO_SIGNALEE",
                301L,
                1L,
                motif,
                date
        );
    }

    private void verifierAucuneInteraction() {

        verifyNoInteractions(
                photoRepository,
                dossierRepository,
                signalementRepository
        );
    }

    private void preparerNouveauDossier() {

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.findByPhoto_Id(1L))
                .thenReturn(Optional.empty());

        when(dossierRepository.save(
                any(DossierModeration.class)
        )).thenAnswer(
                invocation -> invocation.getArgument(0)
        );
    }

    private DossierModeration creerDossierMock(
            int nombreSignalements
    ) {

        DossierModeration dossier =
                mock(DossierModeration.class);

        when(dossier.getId()).thenReturn(10L);

        when(dossier.getPhoto()).thenReturn(photo);

        when(dossier.getNombreSignalements())
                .thenReturn(nombreSignalements);

        when(dossier.getStatut())
                .thenReturn(StatutModeration.EN_ATTENTE);

        when(dossier.getDateCreation())
                .thenReturn(date.minusHours(1));

        when(dossier.getDateDernierSignalement())
                .thenReturn(date);

        return dossier;
    }

    // ==========================================
    // TEST 1 - Événement nul
    // ==========================================

    @Test
    void doitRefuserEvenementNull() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(null)
                );

        assertEquals(
                "Événement obligatoire",
                exception.getMessage()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 2 - EventId nul
    // ==========================================

    @Test
    void doitRefuserEventIdNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.traiterPhotoSignalee(
                        creerEvenement(null, "Test")
                )
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 3 - EventId vide
    // ==========================================

    @Test
    void doitRefuserEventIdVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.traiterPhotoSignalee(
                        creerEvenement("", "Test")
                )
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 4 - EventId composé d'espaces
    // ==========================================

    @Test
    void doitRefuserEventIdBlanc() {

        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.traiterPhotoSignalee(
                        creerEvenement("   ", "Test")
                )
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 5 - EventId trop long
    // ==========================================

    @Test
    void doitRefuserEventIdTropLong() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(
                                        creerEvenement(
                                                "a".repeat(256),
                                                "Test"
                                        )
                                )
                );

        assertEquals(
                "eventId invalide",
                exception.getMessage()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 6 - EventId de 255 caractères
    // ==========================================

    @Test
    void doitAccepterEventIdLongueurMaximale() {

        preparerNouveauDossier();

        String eventId = "a".repeat(255);

        assertTrue(
                moderationService.traiterPhotoSignalee(
                        creerEvenement(eventId, "Test")
                )
        );

        verify(signalementRepository).save(
                argThat(signalement ->
                        eventId.equals(
                                signalement.getEventId()
                        )
                )
        );
    }

    // ==========================================
    // TEST 7 - Motif trop long
    // ==========================================

    @Test
    void doitRefuserMotifTropLong() {

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(
                                        creerEvenement(
                                                event.eventId(),
                                                "a".repeat(2001)
                                        )
                                )
                );

        assertEquals(
                "Motif trop long",
                exception.getMessage()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 8 - Motif de 2000 caractères
    // ==========================================

    @Test
    void doitAccepterMotifLongueurMaximale() {

        preparerNouveauDossier();

        String motif = "a".repeat(2000);

        assertTrue(
                moderationService.traiterPhotoSignalee(
                        creerEvenement(
                                event.eventId(),
                                motif
                        )
                )
        );

        verify(signalementRepository).save(
                argThat(signalement ->
                        motif.equals(signalement.getMotif())
                )
        );
    }

    // ==========================================
    // TEST 9 - Motif facultatif
    // ==========================================

    @Test
    void doitAccepterMotifNull() {

        preparerNouveauDossier();

        assertTrue(
                moderationService.traiterPhotoSignalee(
                        creerEvenement(
                                event.eventId(),
                                null
                        )
                )
        );

        verify(signalementRepository).save(
                argThat(signalement ->
                        signalement.getMotif() == null
                )
        );
    }

    // ==========================================
    // TEST 10 - EventId dupliqué après verrouillage
    // ==========================================

    @Test
    void doitDetecterEvenementDupliqueApresVerrouillage() {

        when(signalementRepository.existsByEventId(
                event.eventId()
        )).thenReturn(false, true);

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        assertFalse(
                moderationService.traiterPhotoSignalee(event)
        );

        verify(signalementRepository, times(2))
                .existsByEventId(event.eventId());

        verify(photoRepository)
                .findByIdForUpdate(1L);

        verify(signalementRepository, never())
                .save(any(SignalementPhoto.class));

        verifyNoInteractions(dossierRepository);
    }

    // ==========================================
    // TEST 11 - Réclamation dupliquée après verrou
    // ==========================================

    @Test
    void doitDetecterReclamationDupliqueeApresVerrouillage() {

        when(signalementRepository.existsByEventId(
                event.eventId()
        )).thenReturn(false);

        when(signalementRepository.existsByReclamationId(
                event.reclamationId()
        )).thenReturn(false, true);

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        assertFalse(
                moderationService.traiterPhotoSignalee(event)
        );

        verify(signalementRepository, times(2))
                .existsByReclamationId(
                        event.reclamationId()
                );

        verify(signalementRepository, never())
                .save(any(SignalementPhoto.class));

        verifyNoInteractions(dossierRepository);
    }

    // ==========================================
    // TEST 12 - Ordre des vérifications
    // ==========================================

    @Test
    void doitVerifierIdempotenceAvantEtApresVerrouillage() {

        preparerNouveauDossier();

        assertTrue(
                moderationService.traiterPhotoSignalee(event)
        );

        var ordre = inOrder(
                signalementRepository,
                photoRepository,
                dossierRepository
        );

        ordre.verify(signalementRepository)
                .existsByEventId(event.eventId());

        ordre.verify(signalementRepository)
                .existsByReclamationId(
                        event.reclamationId()
                );

        ordre.verify(photoRepository)
                .findByIdForUpdate(1L);

        ordre.verify(signalementRepository)
                .existsByEventId(event.eventId());

        ordre.verify(signalementRepository)
                .existsByReclamationId(
                        event.reclamationId()
                );

        ordre.verify(dossierRepository)
                .findByPhoto_Id(1L);
    }

    // ==========================================
    // TEST 13 - Consultation par identifiant
    // ==========================================

    @Test
    void doitConsulterDossierExistant() {

        DossierModeration dossier =
                creerDossierMock(1);

        SignalementPhoto signalement =
                new SignalementPhoto(
                        event.eventId(),
                        event.reclamationId(),
                        dossier,
                        event.motif(),
                        date
                );

        when(dossierRepository.findById(10L))
                .thenReturn(Optional.of(dossier));

        when(signalementRepository
                .findByDossier_IdOrderByDateSignalementAsc(
                        10L
                ))
                .thenReturn(List.of(signalement));

        DossierModerationResponse resultat =
                moderationService.consulterDossier(10L);

        assertEquals(10L, resultat.id());
        assertEquals(1L, resultat.photoId());
        assertEquals(2L, resultat.lieuId());
        assertEquals(photo.getUrl(), resultat.urlPhoto());
        assertEquals(1, resultat.nombreSignalements());

        assertEquals(
                StatutModeration.EN_ATTENTE,
                resultat.statut()
        );

        assertEquals(
                date.minusHours(1),
                resultat.dateCreation()
        );

        assertEquals(
                date,
                resultat.dateDernierSignalement()
        );

        assertEquals(
                1,
                resultat.signalements().size()
        );

        var signalementDto =
                resultat.signalements().get(0);

        assertEquals(
                event.eventId(),
                signalementDto.eventId()
        );

        assertEquals(
                event.reclamationId(),
                signalementDto.reclamationId()
        );

        assertEquals(
                event.motif(),
                signalementDto.motif()
        );

        assertEquals(
                date,
                signalementDto.dateSignalement()
        );
    }

    // ==========================================
    // TEST 14 - Consultation par photo
    // ==========================================

    @Test
    void doitConsulterDossierParPhoto() {

        DossierModeration dossier =
                creerDossierMock(2);

        SignalementPhoto premier =
                new SignalementPhoto(
                        "event-001",
                        301L,
                        dossier,
                        "Premier signalement",
                        date.minusMinutes(30)
                );

        SignalementPhoto deuxieme =
                new SignalementPhoto(
                        "event-002",
                        302L,
                        dossier,
                        "Deuxième signalement",
                        date
                );

        when(dossierRepository.findByPhoto_Id(1L))
                .thenReturn(Optional.of(dossier));

        when(signalementRepository
                .findByDossier_IdOrderByDateSignalementAsc(
                        10L
                ))
                .thenReturn(
                        List.of(premier, deuxieme)
                );

        DossierModerationResponse resultat =
                moderationService
                        .consulterDossierParPhoto(1L);

        assertEquals(10L, resultat.id());
        assertEquals(1L, resultat.photoId());

        assertEquals(
                2,
                resultat.nombreSignalements()
        );

        assertEquals(
                resultat.nombreSignalements(),
                resultat.signalements().size()
        );

        assertEquals(
                "event-001",
                resultat.signalements().get(0).eventId()
        );

        assertEquals(
                "event-002",
                resultat.signalements().get(1).eventId()
        );
    }

    // ==========================================
    // TEST 15 - Dossier inexistant
    // ==========================================

    @Test
    void doitRetourner404PourDossierInexistant() {

        when(dossierRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossier(999L)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verifyNoInteractions(signalementRepository);
    }

    // ==========================================
    // TEST 16 - Photo sans dossier
    // ==========================================

    @Test
    void doitRetourner404PourPhotoSansDossier() {

        when(dossierRepository.findByPhoto_Id(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossierParPhoto(999L)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verifyNoInteractions(signalementRepository);
    }

    // ==========================================
    // TEST 17 - Dossier ID nul
    // ==========================================

    @Test
    void doitRetourner400PourDossierIdNull() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossier(null)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 18 - Dossier ID égal à zéro
    // ==========================================

    @Test
    void doitRetourner400PourDossierIdZero() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossier(0L)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 19 - Photo ID négatif
    // ==========================================

    @Test
    void doitRetourner400PourPhotoIdNegatif() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossierParPhoto(-1L)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifierAucuneInteraction();
    }

    // ==========================================
    // TEST 20 - Photo ID nul
    // ==========================================

    @Test
    void doitRetourner400PourPhotoIdNull() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> moderationService
                                .consulterDossierParPhoto(null)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifierAucuneInteraction();
    }
}