package tn.esprit.tabaani.lieux.producer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.LieuSupprimeEvent;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class LieuProducerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private ObjectMapper objectMapper;

    private LieuProducer lieuProducer;

    private LieuSupprimeEvent suppressionEvent;

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper();

        lieuProducer = new LieuProducer(
                rabbitTemplate,
                objectMapper
        );

        suppressionEvent = objectMapper.readValue("""
                {
                    "eventId": "suppression-test-001",
                    "typeEvenement": "LIEU_SUPPRIME",
                    "lieuId": 2,
                    "nomLieu": "Musée du Bardo"
                }
                """, LieuSupprimeEvent.class);
    }

    // ==========================================
    // TEST 1 - Envoi vers la bonne queue
    // ==========================================

    @Test
    void doitEnvoyerEvenementSuppression() {

        lieuProducer.envoyerSuppression(
                suppressionEvent
        );

        verify(rabbitTemplate).send(
                eq(""),
                eq(RabbitMQConfig.LIEU_SUPPRIME_QUEUE),
                any(Message.class)
        );

        verifyNoMoreInteractions(rabbitTemplate);
    }

    // ==========================================
    // TEST 2 - Contenu JSON
    // ==========================================

    @Test
    void doitConstruireJsonSuppressionCorrect() {

        Message message = publierEtCapturerMessage();

        JsonNode json = objectMapper.readTree(
                message.getBody()
        );

        assertEquals(
                "suppression-test-001",
                json.get("eventId").asText()
        );

        assertEquals(
                "LIEU_SUPPRIME",
                json.get("typeEvenement").asText()
        );

        assertEquals(
                2L,
                json.get("lieuId").asLong()
        );

        assertEquals(
                "Musée du Bardo",
                json.get("nomLieu").asText()
        );
    }

    // ==========================================
    // TEST 3 - Format JSON et encodage UTF-8
    // ==========================================

    @Test
    void doitUtiliserJsonEtUtf8() {

        Message message = publierEtCapturerMessage();

        assertEquals(
                "application/json",
                message.getMessageProperties()
                        .getContentType()
        );

        assertEquals(
                "UTF-8",
                message.getMessageProperties()
                        .getContentEncoding()
        );
    }

    // ==========================================
    // TEST 4 - Message persistant
    // ==========================================

    @Test
    void doitEnvoyerMessagePersistant() {

        Message message = publierEtCapturerMessage();

        assertEquals(
                MessageDeliveryMode.PERSISTENT,
                message.getMessageProperties()
                        .getDeliveryMode()
        );
    }

    // ==========================================
    // TEST 5 - Métadonnées RabbitMQ
    // ==========================================

    @Test
    void doitAjouterMetadonneesEvenement() {

        Message message = publierEtCapturerMessage();

        assertEquals(
                "suppression-test-001",
                message.getMessageProperties()
                        .getMessageId()
        );

        assertEquals(
                "LIEU_SUPPRIME",
                message.getMessageProperties()
                        .getType()
        );
    }

    // ==========================================
    // TEST 6 - Panne RabbitMQ
    // ==========================================

    @Test
    void doitGererErreurPublicationSuppression() {

        doThrow(new AmqpException(
                "RabbitMQ indisponible"
        )).when(rabbitTemplate).send(
                eq(""),
                eq(RabbitMQConfig.LIEU_SUPPRIME_QUEUE),
                any(Message.class)
        );

        assertDoesNotThrow(
                () -> lieuProducer.envoyerSuppression(
                        suppressionEvent
                )
        );

        verify(rabbitTemplate).send(
                eq(""),
                eq(RabbitMQConfig.LIEU_SUPPRIME_QUEUE),
                any(Message.class)
        );

        verifyNoMoreInteractions(rabbitTemplate);
    }

    // ==========================================
    // TEST 7 - Désérialisation du message
    // ==========================================

    @Test
    void doitPermettreDeserialisationEvenement() {

        Message message = publierEtCapturerMessage();

        LieuSupprimeEvent evenementDeserialise =
                objectMapper.readValue(
                        message.getBody(),
                        LieuSupprimeEvent.class
                );

        assertEquals(
                suppressionEvent.eventId(),
                evenementDeserialise.eventId()
        );

        assertEquals(
                suppressionEvent.typeEvenement(),
                evenementDeserialise.typeEvenement()
        );

        assertEquals(
                suppressionEvent.lieuId(),
                evenementDeserialise.lieuId()
        );

        assertEquals(
                suppressionEvent.nomLieu(),
                evenementDeserialise.nomLieu()
        );
    }

    // ==========================================
    // Méthode utilitaire
    // ==========================================

    private Message publierEtCapturerMessage() {

        lieuProducer.envoyerSuppression(
                suppressionEvent
        );

        ArgumentCaptor<Message> captor =
                ArgumentCaptor.forClass(Message.class);

        verify(rabbitTemplate).send(
                eq(""),
                eq(RabbitMQConfig.LIEU_SUPPRIME_QUEUE),
                captor.capture()
        );

        return captor.getValue();
    }
}