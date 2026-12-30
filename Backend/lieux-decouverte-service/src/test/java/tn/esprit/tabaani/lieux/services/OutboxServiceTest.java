package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.core.JacksonException;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.LieuFermeEvent;
import tn.esprit.tabaani.lieux.entities.OutboxEvent;
import tn.esprit.tabaani.lieux.repositories.OutboxEventRepository;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class OutboxServiceTest {

    @Mock
    private OutboxEventRepository outboxRepository;

    private ObjectMapper objectMapper;

    private OutboxService outboxService;

    private LieuFermeEvent evenement;

    private static final String EVENT_ID = "f6-outbox-test-001";

    private static final String TYPE =
            "LIEU_FERME_TEMPORAIREMENT";

    private static final String QUEUE =
            RabbitMQConfig.LIEU_FERME_QUEUE;

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper();

        outboxService = new OutboxService(
                outboxRepository,
                objectMapper
        );

        evenement = new LieuFermeEvent(
                EVENT_ID,
                TYPE,
                100L,
                2L,
                "Musée du Bardo",
                LocalDateTime.of(2027, 1, 10, 8, 0),
                LocalDateTime.of(2027, 1, 10, 16, 0),
                "Travaux de maintenance",
                LocalDateTime.of(2027, 1, 9, 10, 0)
        );
    }

    // ==========================================
    // TEST 1 - Enregistrement valide
    // ==========================================

    @Test
    void doitEnregistrerEvenementValide() {

        OutboxEvent resultat = enregistrerEtCapturer();

        assertEquals(EVENT_ID, resultat.getEventId());
        assertEquals(TYPE, resultat.getTypeEvenement());
        assertEquals(QUEUE, resultat.getRoutingKey());

        assertNotNull(resultat.getPayload());
        assertFalse(resultat.getPayload().isBlank());

        verifyNoMoreInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 2 - Etat initial de l'événement
    // ==========================================

    @Test
    void doitInitialiserEvenementEnAttente() {

        OutboxEvent resultat = enregistrerEtCapturer();

        assertFalse(resultat.estPublie());

        assertNull(resultat.getPublishedAt());
        assertNull(resultat.getLastError());

        assertEquals(0, resultat.getAttempts());

        assertNotNull(resultat.getCreatedAt());
        assertNotNull(resultat.getNextAttemptAt());

        assertEquals(
                resultat.getCreatedAt(),
                resultat.getNextAttemptAt()
        );
    }

    // ==========================================
    // TEST 3 - Contenu JSON correct
    // ==========================================

    @Test
    void doitSerialiserEvenementEnJson() {

        OutboxEvent resultat = enregistrerEtCapturer();

        JsonNode json = objectMapper.readTree(
                resultat.getPayload()
        );

        assertEquals(
                EVENT_ID,
                json.get("eventId").asText()
        );

        assertEquals(
                TYPE,
                json.get("typeEvenement").asText()
        );

        assertEquals(
                100L,
                json.get("fermetureId").asLong()
        );

        assertEquals(
                2L,
                json.get("lieuId").asLong()
        );

        assertEquals(
                "Musée du Bardo",
                json.get("nomLieu").asText()
        );

        assertEquals(
                "Travaux de maintenance",
                json.get("motif").asText()
        );

        assertTrue(json.hasNonNull("dateDebut"));
        assertTrue(json.hasNonNull("dateFin"));
        assertTrue(json.hasNonNull("datePublication"));
    }

    // ==========================================
    // TEST 4 - Compatibilité du contrat F6
    // ==========================================

    @Test
    void doitConserverContratJsonF6() {

        OutboxEvent resultat = enregistrerEtCapturer();

        LieuFermeEvent evenementDeserialise =
                objectMapper.readValue(
                        resultat.getPayload(),
                        LieuFermeEvent.class
                );

        assertEquals(evenement, evenementDeserialise);
    }

    // ==========================================
    // TEST 5 - Event ID nul
    // ==========================================

    @Test
    void doitRefuserEventIdNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        null,
                        TYPE,
                        QUEUE,
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 6 - Event ID vide
    // ==========================================

    @Test
    void doitRefuserEventIdVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        "   ",
                        TYPE,
                        QUEUE,
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 7 - Type nul
    // ==========================================

    @Test
    void doitRefuserTypeNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        EVENT_ID,
                        null,
                        QUEUE,
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 8 - Type vide
    // ==========================================

    @Test
    void doitRefuserTypeVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        EVENT_ID,
                        "   ",
                        QUEUE,
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 9 - Routing key nulle
    // ==========================================

    @Test
    void doitRefuserRoutingKeyNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        EVENT_ID,
                        TYPE,
                        null,
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 10 - Routing key vide
    // ==========================================

    @Test
    void doitRefuserRoutingKeyVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        EVENT_ID,
                        TYPE,
                        "   ",
                        evenement
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 11 - Événement nul
    // ==========================================

    @Test
    void doitRefuserEvenementNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxService.enregistrerEvenement(
                        EVENT_ID,
                        TYPE,
                        QUEUE,
                        null
                )
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 12 - Échec de sérialisation JSON
    // ==========================================

    @Test
    void doitGererErreurSerialisationJson() {

        ObjectMapper mapperEnErreur =
                mock(ObjectMapper.class);

        JacksonException erreurJson =
                mock(JacksonException.class);

        when(mapperEnErreur.writeValueAsString(evenement))
                .thenThrow(erreurJson);

        OutboxService serviceEnErreur =
                new OutboxService(
                        outboxRepository,
                        mapperEnErreur
                );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> serviceEnErreur.enregistrerEvenement(
                                EVENT_ID,
                                TYPE,
                                QUEUE,
                                evenement
                        )
                );

        assertTrue(
                exception.getMessage().contains(EVENT_ID)
        );

        assertSame(
                erreurJson,
                exception.getCause()
        );

        verifyNoInteractions(outboxRepository);
    }

    // ==========================================
    // TEST 13 - Échec de sauvegarde PostgreSQL
    // ==========================================

    @Test
    void doitPropagerErreurSauvegarde() {

        when(outboxRepository.save(
                any(OutboxEvent.class)
        )).thenThrow(
                new IllegalStateException(
                        "PostgreSQL indisponible"
                )
        );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> outboxService.enregistrerEvenement(
                                EVENT_ID,
                                TYPE,
                                QUEUE,
                                evenement
                        )
                );

        assertEquals(
                "PostgreSQL indisponible",
                exception.getMessage()
        );

        verify(outboxRepository)
                .save(any(OutboxEvent.class));
    }

    // ==========================================
    // Méthode utilitaire
    // ==========================================

    private OutboxEvent enregistrerEtCapturer() {

        outboxService.enregistrerEvenement(
                EVENT_ID,
                TYPE,
                QUEUE,
                evenement
        );

        ArgumentCaptor<OutboxEvent> captor =
                ArgumentCaptor.forClass(
                        OutboxEvent.class
                );

        verify(outboxRepository)
                .save(captor.capture());

        return captor.getValue();
    }
}