
package tn.esprit.tabaani.lieux.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.services.OffreCovoiturageService;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import static tn.esprit.tabaani.lieux.services
        .OffreCovoiturageService.ResultatTraitement.*;

class TrajetEventConsumerTest {

    private OffreCovoiturageService offreService;
    private ObjectMapper objectMapper;
    private TrajetEventConsumer consumer;

    private static final String JSON_VALIDE = """
            {
              "eventId": "6ade0080-c820-49de-ad51-bf5da13ec9d2",
              "eventType": "TRAJET_CREE",
              "trajetId": 42,
              "depart": "Tunis",
              "destination": "Tabarka",
              "dateDepart": "2030-06-15T08:00:00",
              "dateArriveeEstimee": "2030-06-15T11:00:00",
              "placesDisponibles": 4,
              "prixParPlace": 25.00,
              "statut": "PROGRAMME",
              "offreDisponible": true,
              "motifIndisponibilite": null,
              "dateEvenement": "2026-12-25T10:00:00.123Z",
              "versionContrat": 1,
              "version": 127
            }
            """;

    @BeforeEach
    void initialiser() {

        offreService =
                mock(OffreCovoiturageService.class);

        objectMapper = JsonMapper.builder().build();

        consumer = new TrajetEventConsumer(
                offreService,
                objectMapper
        );

        when(offreService.traiterEvenement(
                any(TrajetEvent.class)
        )).thenReturn(APPLIQUE);
    }

    // ==========================================
    // Evenements valides
    // ==========================================

    @Test
    void evenementCreationValide() {

        assertDoesNotThrow(
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.trajetId().equals(42L)
                                && event.version().equals(127L)
                                && event.eventType()
                                == TrajetEvent.Type.TRAJET_CREE
                )
        );
    }

    @Test
    void deserialisationEventIdCorrecte() {

        consumer.recevoirEvenement(JSON_VALIDE);

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.eventId().equals(
                                UUID.fromString(
                                        "6ade0080-c820-49de-ad51-bf5da13ec9d2"
                                )
                        )
                )
        );
    }

    @Test
    void evenementModificationValide() {

        String json = JSON_VALIDE.replace(
                "TRAJET_CREE",
                "TRAJET_MODIFIE"
        );

        consumer.recevoirEvenement(json);

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.eventType()
                                == TrajetEvent.Type.TRAJET_MODIFIE
                )
        );
    }

    @Test
    void evenementDisponibiliteValide() {

        String json = JSON_VALIDE.replace(
                "TRAJET_CREE",
                "DISPONIBILITE_MODIFIEE"
        );

        consumer.recevoirEvenement(json);

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.eventType()
                                == TrajetEvent.Type.DISPONIBILITE_MODIFIEE
                )
        );
    }

    @Test
    void evenementAnnulationValide() {

        String json = JSON_VALIDE
                .replace("TRAJET_CREE", "TRAJET_ANNULE")
                .replace("PROGRAMME", "ANNULE")
                .replace(
                        "\"offreDisponible\": true",
                        "\"offreDisponible\": false"
                )
                .replace(
                        "\"motifIndisponibilite\": null",
                        "\"motifIndisponibilite\": \"ANNULE\""
                );

        consumer.recevoirEvenement(json);

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.eventType()
                                == TrajetEvent.Type.TRAJET_ANNULE
                                && !event.offreDisponible()
                )
        );
    }

    @Test
    void evenementSuppressionValide() {

        String json = JSON_VALIDE
                .replace("TRAJET_CREE", "TRAJET_SUPPRIME")
                .replace(
                        "\"offreDisponible\": true",
                        "\"offreDisponible\": false"
                )
                .replace(
                        "\"motifIndisponibilite\": null",
                        "\"motifIndisponibilite\": \"SUPPRIME\""
                );

        consumer.recevoirEvenement(json);

        verify(offreService).traiterEvenement(
                argThat(event ->
                        event.eventType()
                                == TrajetEvent.Type.TRAJET_SUPPRIME
                )
        );
    }

    // ==========================================
    // Idempotence et versions
    // ==========================================

    @Test
    void doublonAccepteSansRetry() {

        when(offreService.traiterEvenement(any()))
                .thenReturn(DOUBLON_IGNORE);

        assertDoesNotThrow(
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    @Test
    void ancienneVersionAccepteeSansRetry() {

        when(offreService.traiterEvenement(any()))
                .thenReturn(VERSION_ANCIENNE_IGNOREE);

        assertDoesNotThrow(
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    // ==========================================
    // Messages JSON invalides
    // ==========================================

    @Test
    void messageNullRejete() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(null)
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void messageVideRejete() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement("")
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void messageEspacesRejete() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement("   ")
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void jsonMalformeRejete() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(
                        "{\"eventId\":"
                )
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void jsonNullRejete() {

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement("null")
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void typeEvenementInconnuRejete() {

        String json = JSON_VALIDE.replace(
                "TRAJET_CREE",
                "EVENEMENT_INCONNU"
        );

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(json)
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void uuidInvalideRejete() {

        String json = JSON_VALIDE.replace(
                "6ade0080-c820-49de-ad51-bf5da13ec9d2",
                "uuid-invalide"
        );

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(json)
        );

        verifyNoInteractions(offreService);
    }

    @Test
    void dateInvalideRejetee() {

        String json = JSON_VALIDE.replace(
                "2030-06-15T08:00:00",
                "date-invalide"
        );

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(json)
        );

        verifyNoInteractions(offreService);
    }

    // ==========================================
    // Erreurs metier definitives
    // ==========================================

    @Test
    void evenementInvalideRejeteSansRetry() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalArgumentException(
                        "Evenement invalide"
                ));

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    @Test
    void collisionEventIdRejeteeSansRetry() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalArgumentException(
                        "Collision EventId"
                ));

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    @Test
    void contratIncompatibleRejeteSansRetry() {

        String json = JSON_VALIDE.replace(
                "\"versionContrat\": 1",
                "\"versionContrat\": 2"
        );

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalArgumentException(
                        "Version contrat incompatible"
                ));

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(json)
        );

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    // ==========================================
    // Retry et reprise
    // ==========================================

    @Test
    void succesDeuxiemeTentative() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalStateException(
                        "PostgreSQL indisponible"
                ))
                .thenReturn(APPLIQUE);

        assertDoesNotThrow(
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(2))
                .traiterEvenement(any());
    }

    @Test
    void succesTroisiemeTentative() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalStateException(
                        "Erreur temporaire 1"
                ))
                .thenThrow(new IllegalStateException(
                        "Erreur temporaire 2"
                ))
                .thenReturn(APPLIQUE);

        assertDoesNotThrow(
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(3))
                .traiterEvenement(any());
    }

    @Test
    void troisEchecsProvoquentRejet() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalStateException(
                        "PostgreSQL indisponible"
                ));

        AmqpRejectAndDontRequeueException exception =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirEvenement(JSON_VALIDE)
                );

        assertInstanceOf(
                IllegalStateException.class,
                exception.getCause()
        );

        verify(offreService, times(3))
                .traiterEvenement(any());
    }

    @Test
    void erreurDefinitiveApresErreurTemporaire() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalStateException(
                        "Erreur temporaire"
                ))
                .thenThrow(new IllegalArgumentException(
                        "Evenement invalide"
                ));

        assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> consumer.recevoirEvenement(JSON_VALIDE)
        );

        verify(offreService, times(2))
                .traiterEvenement(any());
    }

    @Test
    void exceptionAmqpPropageeSansRetry() {

        AmqpRejectAndDontRequeueException rejet =
                new AmqpRejectAndDontRequeueException(
                        "Rejet definitif"
                );

        when(offreService.traiterEvenement(any()))
                .thenThrow(rejet);

        AmqpRejectAndDontRequeueException resultat =
                assertThrows(
                        AmqpRejectAndDontRequeueException.class,
                        () -> consumer.recevoirEvenement(JSON_VALIDE)
                );

        assertSame(rejet, resultat);

        verify(offreService, times(1))
                .traiterEvenement(any());
    }

    @Test
    void interruptionPendantRetry() {

        when(offreService.traiterEvenement(any()))
                .thenThrow(new IllegalStateException(
                        "Erreur temporaire"
                ));

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    AmqpRejectAndDontRequeueException.class,
                    () -> consumer.recevoirEvenement(JSON_VALIDE)
            );

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

            verify(offreService, times(1))
                    .traiterEvenement(any());

        } finally {

            Thread.interrupted();
        }
    }
}
