package tn.esprit.tabaani.lieux.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataAccessResourceFailureException;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import tn.esprit.tabaani.lieux.dto.PhotoSignaleeEvent;
import tn.esprit.tabaani.lieux.services.ModerationPhotoService;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class PhotoSignaleeConsumerTest {

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ModerationPhotoService moderationService;

    @InjectMocks
    private PhotoSignaleeConsumer consumer;

    private PhotoSignaleeEvent event;

    private String message;

    @BeforeEach
    void setUp() {

        event = new PhotoSignaleeEvent(
                "event-f5-consumer-001",
                "PHOTO_SIGNALEE",
                401L,
                1L,
                "Signalement de test",
                LocalDateTime.of(
                        2026, 12, 24, 10, 0
                )
        );

        message = """
                {
                    "eventId": "event-f5-consumer-001",
                    "typeEvenement": "PHOTO_SIGNALEE",
                    "reclamationId": 401,
                    "photoId": 1,
                    "motif": "Signalement de test",
                    "dateSignalement": "2026-12-24T10:00:00"
                }
                """;
    }

    private void preparerDeserialisation() {

        when(objectMapper.readValue(
                message,
                PhotoSignaleeEvent.class
        )).thenReturn(event);
    }

    private RuntimeException erreurTechnique() {

        return new DataAccessResourceFailureException(
                "PostgreSQL temporairement indisponible"
        );
    }

    // ==========================================
    // TEST 1 - Message valide
    // ==========================================

    @Test
    void doitTraiterMessageValide() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenReturn(true);

        assertDoesNotThrow(
                () -> consumer.recevoirPhotoSignalee(message)
        );

        verify(objectMapper).readValue(
                message,
                PhotoSignaleeEvent.class
        );

        verify(moderationService, times(1))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 2 - Événement déjà traité
    // ==========================================

    @Test
    void doitAccepterDoublonSansRetry() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenReturn(false);

        assertDoesNotThrow(
                () -> consumer.recevoirPhotoSignalee(message)
        );

        verify(moderationService, times(1))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 3 - Message nul
    // ==========================================

    @Test
    void doitRejeterMessageNull() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirPhotoSignalee(null)
        );

        verifyNoInteractions(
                objectMapper,
                moderationService
        );
    }

    // ==========================================
    // TEST 4 - Message vide
    // ==========================================

    @Test
    void doitRejeterMessageVide() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirPhotoSignalee("")
        );

        verifyNoInteractions(
                objectMapper,
                moderationService
        );
    }

    // ==========================================
    // TEST 5 - Message blanc
    // ==========================================

    @Test
    void doitRejeterMessageBlanc() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirPhotoSignalee("   ")
        );

        verifyNoInteractions(
                objectMapper,
                moderationService
        );
    }

    // ==========================================
    // TEST 6 - JSON malformé
    // ==========================================

    @Test
    void doitRejeterJsonMalforme() {

        String jsonInvalide =
                "{\"eventId\":";

        JacksonException erreurJson =
                mock(JacksonException.class);

        when(objectMapper.readValue(
                jsonInvalide,
                PhotoSignaleeEvent.class
        )).thenThrow(erreurJson);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirPhotoSignalee(
                                jsonInvalide
                        )
                );

        assertSame(
                erreurJson,
                exception.getCause()
        );

        verifyNoInteractions(moderationService);
    }

    // ==========================================
    // TEST 7 - JSON représentant null
    // ==========================================

    @Test
    void doitRejeterEvenementDeserialiseNull() {

        when(objectMapper.readValue(
                "null",
                PhotoSignaleeEvent.class
        )).thenReturn(null);

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirPhotoSignalee("null")
        );

        verifyNoInteractions(moderationService);
    }

    // ==========================================
    // TEST 8 - Erreur métier sans retry
    // ==========================================

    @Test
    void doitRejeterErreurMetierSansRetry() {

        preparerDeserialisation();

        IllegalArgumentException erreur =
                new IllegalArgumentException(
                        "Photo introuvable"
                );

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirPhotoSignalee(message)
                );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(moderationService, times(1))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 9 - Succès à la deuxième tentative
    // ==========================================

    @Test
    void doitReussirDeuxiemeTentative() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreurTechnique())
                .thenReturn(true);

        assertDoesNotThrow(
                () -> consumer.recevoirPhotoSignalee(message)
        );

        verify(moderationService, times(2))
                .traiterPhotoSignalee(event);

        verify(objectMapper, times(1))
                .readValue(
                        message,
                        PhotoSignaleeEvent.class
                );
    }

    // ==========================================
    // TEST 10 - Succès à la troisième tentative
    // ==========================================

    @Test
    void doitReussirTroisiemeTentative() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreurTechnique())
                .thenThrow(erreurTechnique())
                .thenReturn(true);

        assertDoesNotThrow(
                () -> consumer.recevoirPhotoSignalee(message)
        );

        verify(moderationService, times(3))
                .traiterPhotoSignalee(event);

        verify(objectMapper, times(1))
                .readValue(
                        message,
                        PhotoSignaleeEvent.class
                );
    }

    // ==========================================
    // TEST 11 - Échec définitif après trois essais
    // ==========================================

    @Test
    void doitRejeterApresTroisTentatives() {

        preparerDeserialisation();

        RuntimeException erreur =
                erreurTechnique();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirPhotoSignalee(message)
                );

        assertEquals(
                "Échec F5 après trois tentatives",
                exception.getMessage()
        );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(moderationService, times(3))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 12 - Doublon détecté après retry
    // ==========================================

    @Test
    void doitAccepterDoublonApresRetry() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreurTechnique())
                .thenReturn(false);

        assertDoesNotThrow(
                () -> consumer.recevoirPhotoSignalee(message)
        );

        verify(moderationService, times(2))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 13 - Erreur métier après retry
    // ==========================================

    @Test
    void doitArreterRetrySurErreurMetier() {

        preparerDeserialisation();

        IllegalArgumentException erreur =
                new IllegalArgumentException(
                        "Événement invalide"
                );

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreurTechnique())
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirPhotoSignalee(message)
                );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(moderationService, times(2))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 14 - Rejet AMQP déjà demandé
    // ==========================================

    @Test
    void doitPropagerRejetAmqpSansRetry() {

        preparerDeserialisation();

        AmqpRejectAndDontRequeueException erreur =
                new AmqpRejectAndDontRequeueException(
                        "Rejet définitif"
                );

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirPhotoSignalee(message)
                );

        assertSame(erreur, exception);

        verify(moderationService, times(1))
                .traiterPhotoSignalee(event);
    }

    // ==========================================
    // TEST 15 - Interruption pendant le retry
    // ==========================================

    @Test
    void doitArreterRetrySiThreadInterrompu() {

        preparerDeserialisation();

        when(moderationService
                .traiterPhotoSignalee(event))
                .thenAnswer(invocation -> {

                    Thread.currentThread().interrupt();

                    throw erreurTechnique();
                });

        try {

            AmqpRejectAndDontRequeueException exception =
                    assertThrows(
                            AmqpRejectAndDontRequeueException.class,
                            () -> consumer.recevoirPhotoSignalee(message)
                    );

            assertEquals(
                    "Traitement F5 interrompu",
                    exception.getMessage()
            );

            assertInstanceOf(
                    InterruptedException.class,
                    exception.getCause()
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

            verify(moderationService, times(1))
                    .traiterPhotoSignalee(event);

        } finally {

            // Nettoyage du thread utilisé par JUnit
            Thread.interrupted();
        }
    }
}