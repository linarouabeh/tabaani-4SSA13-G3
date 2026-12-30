package tn.esprit.tabaani.lieux.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.CannotAcquireLockException;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrajetAnnuleConsumerTest {

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private VisitePlanifieeService visiteService;

    @InjectMocks
    private TrajetAnnuleConsumer consumer;

    private TrajetAnnuleEvent event;

    private String message;

    @BeforeEach
    void setUp() {

        event = new TrajetAnnuleEvent(
                "event-f7-consumer-001",
                "TRAJET_ANNULE",
                50L,
                "Annulation par le conducteur",
                LocalDateTime.of(
                        2026, 12, 25, 10, 0
                )
        );

        message = """
                {
                    "eventId": "event-f7-consumer-001",
                    "typeEvenement": "TRAJET_ANNULE",
                    "trajetId": 50,
                    "motif": "Annulation par le conducteur",
                    "datePublication": "2026-12-25T10:00:00"
                }
                """;
    }

    private void preparerDeserialisation() {

        when(objectMapper.readValue(
                message,
                TrajetAnnuleEvent.class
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

        when(visiteService.traiterTrajetAnnule(event))
                .thenReturn(2);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(objectMapper).readValue(
                message,
                TrajetAnnuleEvent.class
        );

        verify(visiteService, times(1))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 2 - Evenement deja traite
    // ==========================================

    @Test
    void doitAccepterDoublonSansRetry() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenReturn(0);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(visiteService, times(1))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 3 - Message null
    // ==========================================

    @Test
    void doitRejeterMessageNull() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirTrajetAnnule(null)
        );

        verifyNoInteractions(
                objectMapper,
                visiteService
        );
    }

    // ==========================================
    // TEST 4 - Message vide
    // ==========================================

    @Test
    void doitRejeterMessageVide() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirTrajetAnnule("")
        );

        verifyNoInteractions(
                objectMapper,
                visiteService
        );
    }

    // ==========================================
    // TEST 5 - Message blanc
    // ==========================================

    @Test
    void doitRejeterMessageBlanc() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirTrajetAnnule("   ")
        );

        verifyNoInteractions(
                objectMapper,
                visiteService
        );
    }

    // ==========================================
    // TEST 6 - JSON malforme
    // ==========================================

    @Test
    void doitRejeterJsonMalforme() {

        String jsonInvalide = "{\"eventId\":";

        JacksonException erreurJson =
                mock(JacksonException.class);

        when(objectMapper.readValue(
                jsonInvalide,
                TrajetAnnuleEvent.class
        )).thenThrow(erreurJson);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirTrajetAnnule(
                                jsonInvalide
                        )
                );

        assertSame(
                erreurJson,
                exception.getCause()
        );

        verifyNoInteractions(visiteService);
    }

    // ==========================================
    // TEST 7 - Evenement deserialise null
    // ==========================================

    @Test
    void doitRejeterEvenementDeserialiseNull() {

        when(objectMapper.readValue(
                "null",
                TrajetAnnuleEvent.class
        )).thenReturn(null);

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirTrajetAnnule("null")
        );

        verifyNoInteractions(visiteService);
    }

    // ==========================================
    // TEST 8 - Erreur metier sans retry
    // ==========================================

    @Test
    void doitRejeterErreurMetierSansRetry() {

        preparerDeserialisation();

        IllegalArgumentException erreur =
                new IllegalArgumentException(
                        "Evenement TrajetAnnule invalide"
                );

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirTrajetAnnule(message)
                );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(visiteService, times(1))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 9 - Succes a la deuxieme tentative
    // ==========================================

    @Test
    void doitReussirDeuxiemeTentative() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreurTechnique())
                .thenReturn(2);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(visiteService, times(2))
                .traiterTrajetAnnule(event);

        verify(objectMapper, times(1))
                .readValue(
                        message,
                        TrajetAnnuleEvent.class
                );
    }

    // ==========================================
    // TEST 10 - Succes a la troisieme tentative
    // ==========================================

    @Test
    void doitReussirTroisiemeTentative() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreurTechnique())
                .thenThrow(erreurTechnique())
                .thenReturn(1);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(visiteService, times(3))
                .traiterTrajetAnnule(event);

        verify(objectMapper, times(1))
                .readValue(
                        message,
                        TrajetAnnuleEvent.class
                );
    }

    // ==========================================
    // TEST 11 - Echec definitif apres trois essais
    // ==========================================

    @Test
    void doitRejeterApresTroisTentatives() {

        preparerDeserialisation();

        RuntimeException erreur =
                erreurTechnique();

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirTrajetAnnule(message)
                );

        assertEquals(
                "Échec F7 après trois tentatives.",
                exception.getMessage()
        );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(visiteService, times(3))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 12 - Doublon detecte apres retry
    // ==========================================

    @Test
    void doitAccepterDoublonApresRetry() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreurTechnique())
                .thenReturn(0);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(visiteService, times(2))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 13 - Erreur metier apres retry
    // ==========================================

    @Test
    void doitArreterRetrySurErreurMetier() {

        preparerDeserialisation();

        IllegalArgumentException erreur =
                new IllegalArgumentException(
                        "Evenement invalide"
                );

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreurTechnique())
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirTrajetAnnule(message)
                );

        assertSame(
                erreur,
                exception.getCause()
        );

        verify(visiteService, times(2))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 14 - Rejet AMQP deja demande
    // ==========================================

    @Test
    void doitPropagerRejetAmqpSansRetry() {

        preparerDeserialisation();

        AmqpRejectAndDontRequeueException erreur =
                new AmqpRejectAndDontRequeueException(
                        "Rejet definitif"
                );

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(erreur);

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirTrajetAnnule(message)
                );

        assertSame(erreur, exception);

        verify(visiteService, times(1))
                .traiterTrajetAnnule(event);
    }

    // ==========================================
    // TEST 15 - Interruption pendant le retry
    // ==========================================

    @Test
    void doitArreterRetrySiThreadInterrompu() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenAnswer(invocation -> {

                    Thread.currentThread().interrupt();

                    throw erreurTechnique();
                });

        try {

            AmqpRejectAndDontRequeueException exception =
                    assertThrows(
                            AmqpRejectAndDontRequeueException.class,
                            () -> consumer.recevoirTrajetAnnule(message)
                    );

            assertEquals(
                    "Traitement F7 interrompu.",
                    exception.getMessage()
            );

            assertInstanceOf(
                    InterruptedException.class,
                    exception.getCause()
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

            verify(visiteService, times(1))
                    .traiterTrajetAnnule(event);

        } finally {

            Thread.interrupted();
        }
    }

    // ==========================================
    // TEST 16 - Conflit de verrouillage temporaire
    // ==========================================

    @Test
    void doitReessayerApresConflitVerrouillage() {

        preparerDeserialisation();

        when(visiteService.traiterTrajetAnnule(event))
                .thenThrow(
                        new CannotAcquireLockException(
                                "Verrou PostgreSQL indisponible"
                        )
                )
                .thenReturn(1);

        assertDoesNotThrow(
                () -> consumer.recevoirTrajetAnnule(message)
        );

        verify(visiteService, times(2))
                .traiterTrajetAnnule(event);

        verify(objectMapper, times(1))
                .readValue(
                        message,
                        TrajetAnnuleEvent.class
                );
    }
}