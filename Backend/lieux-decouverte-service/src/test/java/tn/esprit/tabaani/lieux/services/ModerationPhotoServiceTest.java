package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tn.esprit.tabaani.lieux.dto.PhotoSignaleeEvent;
import tn.esprit.tabaani.lieux.entities.DossierModeration;
import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.entities.SignalementPhoto;
import tn.esprit.tabaani.lieux.entities.StatutModeration;

import tn.esprit.tabaani.lieux.repositories.DossierModerationRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;
import tn.esprit.tabaani.lieux.repositories.SignalementPhotoRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class ModerationPhotoServiceTest {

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

    private LocalDateTime dateSignalement;

    @BeforeEach
    void setUp() {

        photo = new Photo();
        photo.setId(1L);
        photo.setUrl("https://example.com/photo.jpg");

        dateSignalement = LocalDateTime.of(
                2026, 12, 24, 10, 0
        );

        event = new PhotoSignaleeEvent(
                "event-f5-001",
                "PHOTO_SIGNALEE",
                101L,
                1L,
                "Photo signalée",
                dateSignalement
        );
    }

    // ==========================================
    // TEST 1 - Création du premier dossier
    // ==========================================

    @Test
    void doitCreerPremierDossier() {

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.findByPhoto_Id(1L))
                .thenReturn(Optional.empty());

        when(dossierRepository.save(
                any(DossierModeration.class)
        )).thenAnswer(invocation ->
                invocation.getArgument(0)
        );

        boolean resultat =
                moderationService.traiterPhotoSignalee(event);

        assertTrue(resultat);

        verify(signalementRepository).save(
                argThat(signalement ->
                        signalement.getReclamationId().equals(101L)
                                && signalement.getEventId().equals("event-f5-001")
                                && signalement.getDossier().getPhoto().equals(photo)
                                && signalement.getDossier().getNombreSignalements() == 1
                                && signalement.getDossier().getStatut()
                                == StatutModeration.EN_ATTENTE
                                && signalement.getDossier()
                                .getDateDernierSignalement()
                                .equals(dateSignalement)
                )
        );

        verify(dossierRepository, times(2))
                .save(any(DossierModeration.class));
    }

    // ==========================================
    // TEST 2 - Regroupement des signalements
    // ==========================================

    @Test
    void doitAjouterSignalementAuDossierExistant() {

        DossierModeration dossier =
                new DossierModeration(
                        photo,
                        dateSignalement.minusHours(1)
                );

        dossier.setNombreSignalements(1);

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.findByPhoto_Id(1L))
                .thenReturn(Optional.of(dossier));

        boolean resultat =
                moderationService.traiterPhotoSignalee(event);

        assertTrue(resultat);

        assertEquals(
                2,
                dossier.getNombreSignalements()
        );

        assertEquals(
                StatutModeration.EN_ATTENTE,
                dossier.getStatut()
        );

        assertEquals(
                dateSignalement,
                dossier.getDateDernierSignalement()
        );

        verify(signalementRepository)
                .save(any(SignalementPhoto.class));

        verify(dossierRepository).save(dossier);
    }

    // ==========================================
    // TEST 3 - Événement dupliqué
    // ==========================================

    @Test
    void doitIgnorerEvenementDuplique() {

        when(signalementRepository.existsByEventId(
                event.eventId()
        )).thenReturn(true);

        boolean resultat =
                moderationService.traiterPhotoSignalee(event);

        assertFalse(resultat);

        verify(signalementRepository)
                .existsByEventId(event.eventId());

        verify(signalementRepository, never())
                .existsByReclamationId(anyLong());

        verify(signalementRepository, never())
                .save(any(SignalementPhoto.class));

        verifyNoInteractions(
                photoRepository,
                dossierRepository
        );
    }

    // ==========================================
    // TEST 4 - Réclamation dupliquée
    // ==========================================

    @Test
    void doitIgnorerReclamationDupliquee() {

        PhotoSignaleeEvent nouvelEvent =
                new PhotoSignaleeEvent(
                        "event-f5-002",
                        "PHOTO_SIGNALEE",
                        101L,
                        1L,
                        "Même réclamation",
                        dateSignalement
                );

        when(signalementRepository.existsByEventId(
                nouvelEvent.eventId()
        )).thenReturn(false);

        when(signalementRepository.existsByReclamationId(
                101L
        )).thenReturn(true);

        boolean resultat =
                moderationService.traiterPhotoSignalee(
                        nouvelEvent
                );

        assertFalse(resultat);

        verify(signalementRepository)
                .existsByEventId(nouvelEvent.eventId());

        verify(signalementRepository)
                .existsByReclamationId(101L);

        verify(signalementRepository, never())
                .save(any(SignalementPhoto.class));

        verifyNoInteractions(
                photoRepository,
                dossierRepository
        );
    }

    // ==========================================
    // TEST 5 - Photo inexistante
    // ==========================================

    @Test
    void doitRefuserPhotoInexistante() {

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(event)
                );

        assertTrue(
                exception.getMessage()
                        .contains("Photo introuvable")
        );

        verify(signalementRepository)
                .existsByEventId(event.eventId());

        verify(signalementRepository)
                .existsByReclamationId(event.reclamationId());

        verify(photoRepository)
                .findByIdForUpdate(1L);

        verify(signalementRepository, never())
                .save(any(SignalementPhoto.class));

        verifyNoInteractions(dossierRepository);
    }

    // ==========================================
    // TEST 6 - Type d'événement invalide
    // ==========================================

    @Test
    void doitRefuserTypeEvenementInvalide() {

        PhotoSignaleeEvent eventInvalide =
                new PhotoSignaleeEvent(
                        "event-invalide",
                        "TRAJET_ANNULE",
                        101L,
                        1L,
                        "Type incorrect",
                        dateSignalement
                );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(eventInvalide)
                );

        assertEquals(
                "Type d'événement invalide",
                exception.getMessage()
        );

        verifyNoInteractions(
                photoRepository,
                dossierRepository,
                signalementRepository
        );
    }

    // ==========================================
    // TEST 7 - Photo ID invalide
    // ==========================================

    @Test
    void doitRefuserPhotoIdInvalide() {

        PhotoSignaleeEvent eventInvalide =
                new PhotoSignaleeEvent(
                        "event-invalide",
                        "PHOTO_SIGNALEE",
                        101L,
                        -1L,
                        "Photo invalide",
                        dateSignalement
                );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(eventInvalide)
                );

        assertEquals(
                "photoId invalide",
                exception.getMessage()
        );

        verifyNoInteractions(
                photoRepository,
                dossierRepository,
                signalementRepository
        );
    }

    // ==========================================
    // TEST 8 - Réclamation ID invalide
    // ==========================================

    @Test
    void doitRefuserReclamationIdInvalide() {

        PhotoSignaleeEvent eventInvalide =
                new PhotoSignaleeEvent(
                        "event-invalide",
                        "PHOTO_SIGNALEE",
                        -1L,
                        1L,
                        "Réclamation invalide",
                        dateSignalement
                );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(eventInvalide)
                );

        assertEquals(
                "reclamationId invalide",
                exception.getMessage()
        );

        verifyNoInteractions(
                photoRepository,
                dossierRepository,
                signalementRepository
        );
    }

    // ==========================================
    // TEST 9 - Date manquante
    // ==========================================

    @Test
    void doitRefuserDateSignalementManquante() {

        PhotoSignaleeEvent eventInvalide =
                new PhotoSignaleeEvent(
                        "event-invalide",
                        "PHOTO_SIGNALEE",
                        101L,
                        1L,
                        "Date manquante",
                        null
                );

        IllegalArgumentException exception =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> moderationService
                                .traiterPhotoSignalee(eventInvalide)
                );

        assertEquals(
                "Date du signalement obligatoire",
                exception.getMessage()
        );

        verifyNoInteractions(
                photoRepository,
                dossierRepository,
                signalementRepository
        );
    }

    // ==========================================
    // TEST 10 - Ancien événement reçu en retard
    // ==========================================

    @Test
    void doitConserverDateDernierSignalementPlusRecente() {

        LocalDateTime dateRecente =
                dateSignalement.plusHours(2);

        DossierModeration dossier =
                new DossierModeration(
                        photo,
                        dateRecente
                );

        dossier.setNombreSignalements(2);

        dossier.setDateDernierSignalement(
                dateRecente
        );

        when(photoRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.findByPhoto_Id(1L))
                .thenReturn(Optional.of(dossier));

        boolean resultat =
                moderationService.traiterPhotoSignalee(event);

        assertTrue(resultat);

        assertEquals(
                3,
                dossier.getNombreSignalements()
        );

        assertEquals(
                dateRecente,
                dossier.getDateDernierSignalement()
        );

        verify(signalementRepository)
                .save(any(SignalementPhoto.class));

        verify(dossierRepository).save(dossier);
    }
}