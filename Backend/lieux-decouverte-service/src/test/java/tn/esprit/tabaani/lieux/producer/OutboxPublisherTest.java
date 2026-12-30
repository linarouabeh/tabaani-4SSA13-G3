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
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.entities.OutboxEvent;
import tn.esprit.tabaani.lieux.repositories.OutboxEventRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private OutboxPublisher outboxPublisher;

    private OutboxEvent evenement;

    private static final String EVENT_ID = "f6-publisher-001";

    private static final String TYPE =
            "LIEU_FERME_TEMPORAIREMENT";

    private static final String QUEUE =
            RabbitMQConfig.LIEU_FERME_QUEUE;

    private static final String PAYLOAD = """
            {
                "eventId": "f6-publisher-001",
                "typeEvenement": "LIEU_FERME_TEMPORAIREMENT",
                "fermetureId": 100,
                "lieuId": 2,
                "nomLieu": "Musée du Bardo",
                "dateDebut": "2027-01-10T08:00:00",
                "dateFin": "2027-01-10T16:00:00",
                "motif": "Travaux de maintenance",
                "datePublication": "2027-01-09T10:00:00"
            }
            """;

    @BeforeEach
    void setUp() {

        outboxPublisher = new OutboxPublisher(
                outboxRepository,
                rabbitTemplate
        );

        evenement = new OutboxEvent(
                EVENT_ID,
                TYPE,
                QUEUE,
                PAYLOAD
        );
    }

    // ==========================================
    // TEST 1 - Aucun événement en attente
    // ==========================================

    @Test
    void neDoitRienPublierSiOutboxVide() {

        when(outboxRepository.trouverEvenementsEnAttente(
                any(LocalDateTime.class)
        )).thenReturn(List.of());

        outboxPublisher.publierEvenementsEnAttente();

        verify(outboxRepository)
                .trouverEvenementsEnAttente(
                        any(LocalDateTime.class)
                );

        verifyNoInteractions(rabbitTemplate);
    }

    // ==========================================
    // TEST 2 - Confirmation ACK
    // ==========================================

    @Test
    void doitMarquerEvenementPublieApresAck() {

        preparerEvenements(evenement);

        simulerAck();

        outboxPublisher.publierEvenementsEnAttente();

        assertTrue(evenement.estPublie());
        assertNotNull(evenement.getPublishedAt());
        assertEquals(1, evenement.getAttempts());
        assertNull(evenement.getLastError());

        verify(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );
    }

    // ==========================================
    // TEST 3 - Confirmation NACK
    // ==========================================

    @Test
    void doitConserverEvenementApresNack() {

        preparerEvenements(evenement);

        doAnswer(invocation -> {

            CorrelationData correlationData =
                    invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(
                            false,
                            "Publication refusée"
                    )
            );

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publierEvenementsEnAttente();

        assertEvenementEnEchec(evenement, 1);

        assertTrue(
                evenement.getLastError()
                        .contains("Publication refusée")
        );
    }

    // ==========================================
    // TEST 4 - Message non routé malgré ACK
    // ==========================================

    @Test
    void doitConserverMessageNonRoute() {

        preparerEvenements(evenement);

        doAnswer(invocation -> {

            Message message =
                    invocation.getArgument(2);

            CorrelationData correlationData =
                    invocation.getArgument(3);

            ReturnedMessage returnedMessage =
                    new ReturnedMessage(
                            message,
                            312,
                            "NO_ROUTE",
                            "",
                            QUEUE
                    );

            correlationData.setReturned(returnedMessage);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(
                            true,
                            null
                    )
            );

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publierEvenementsEnAttente();

        assertEvenementEnEchec(evenement, 1);

        assertTrue(
                evenement.getLastError()
                        .contains("Message non routé")
        );

        assertTrue(
                evenement.getLastError()
                        .contains("NO_ROUTE")
        );
    }

    // ==========================================
    // TEST 5 - RabbitMQ indisponible
    // ==========================================

    @Test
    void doitConserverEvenementSiRabbitMqIndisponible() {

        preparerEvenements(evenement);

        doThrow(
                new AmqpException("RabbitMQ indisponible")
        ).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        assertDoesNotThrow(
                () -> outboxPublisher
                        .publierEvenementsEnAttente()
        );

        assertEvenementEnEchec(evenement, 1);

        assertEquals(
                "RabbitMQ indisponible",
                evenement.getLastError()
        );
    }

    // ==========================================
    // TEST 6 - Timeout de confirmation
    // ==========================================

    @Test
    void doitConserverEvenementSiConfirmationExpire() {

        preparerEvenements(evenement);

        // Le mock ne complète jamais la confirmation.
        // Le producteur attendra réellement 5 secondes.

        doNothing().when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publierEvenementsEnAttente();

        assertEvenementEnEchec(evenement, 1);
    }

    // ==========================================
    // TEST 7 - Publication de plusieurs événements
    // ==========================================

    @Test
    void doitPublierPlusieursEvenements() {

        OutboxEvent evenement2 =
                creerEvenement("f6-publisher-002");

        OutboxEvent evenement3 =
                creerEvenement("f6-publisher-003");

        preparerEvenements(
                evenement,
                evenement2,
                evenement3
        );

        simulerAck();

        outboxPublisher.publierEvenementsEnAttente();

        assertTrue(evenement.estPublie());
        assertTrue(evenement2.estPublie());
        assertTrue(evenement3.estPublie());

        assertEquals(1, evenement.getAttempts());
        assertEquals(1, evenement2.getAttempts());
        assertEquals(1, evenement3.getAttempts());

        verify(rabbitTemplate, times(3)).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );
    }

    // ==========================================
    // TEST 8 - Un échec ne bloque pas le lot
    // ==========================================

    @Test
    void doitContinuerApresEchecUnEvenement() {

        OutboxEvent evenement2 =
                creerEvenement("f6-publisher-002");

        preparerEvenements(evenement, evenement2);

        doAnswer(invocation -> {

            Message message =
                    invocation.getArgument(2);

            CorrelationData correlationData =
                    invocation.getArgument(3);

            if (EVENT_ID.equals(
                    message.getMessageProperties()
                            .getMessageId()
            )) {

                throw new AmqpException(
                        "Erreur premier événement"
                );
            }

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(
                            true,
                            null
                    )
            );

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publierEvenementsEnAttente();

        assertEvenementEnEchec(evenement, 1);

        assertTrue(evenement2.estPublie());
        assertEquals(1, evenement2.getAttempts());

        verify(rabbitTemplate, times(2)).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );
    }

    // ==========================================
    // TEST 9 - Récupération après une panne
    // ==========================================

    @Test
    void doitPublierEvenementLorsNouvelleTentative() {

        preparerEvenements(evenement);

        doThrow(
                new AmqpException("RabbitMQ indisponible")
        ).doAnswer(invocation -> {

            CorrelationData correlationData =
                    invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(
                            true,
                            null
                    )
            );

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        // Première tentative : échec

        outboxPublisher.publierEvenementsEnAttente();

        assertEvenementEnEchec(evenement, 1);

        // Deuxième tentative : succès.
        // Le repository mocké simule un événement
        // redevenu éligible après le délai de retry.

        outboxPublisher.publierEvenementsEnAttente();

        assertTrue(evenement.estPublie());
        assertNotNull(evenement.getPublishedAt());
        assertEquals(2, evenement.getAttempts());
        assertNull(evenement.getLastError());

        verify(rabbitTemplate, times(2)).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );
    }

    // ==========================================
    // TEST 10 - Format et métadonnées RabbitMQ
    // ==========================================

    @Test
    void doitConstruireMessageRabbitMqCorrect() {

        preparerEvenements(evenement);

        simulerAck();

        outboxPublisher.publierEvenementsEnAttente();

        ArgumentCaptor<Message> captor =
                ArgumentCaptor.forClass(Message.class);

        verify(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                captor.capture(),
                any(CorrelationData.class)
        );

        Message message = captor.getValue();

        assertEquals(
                PAYLOAD,
                new String(
                        message.getBody(),
                        StandardCharsets.UTF_8
                )
        );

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

        assertEquals(
                MessageDeliveryMode.PERSISTENT,
                message.getMessageProperties()
                        .getDeliveryMode()
        );

        assertEquals(
                EVENT_ID,
                message.getMessageProperties()
                        .getMessageId()
        );

        assertEquals(
                TYPE,
                message.getMessageProperties()
                        .getType()
        );
    }

    // ==========================================
    // TEST 11 - Interruption du traitement
    // ==========================================

    @Test
    void doitArreterTraitementSiThreadInterrompu() {

        OutboxEvent evenement2 =
                creerEvenement("f6-publisher-002");

        preparerEvenements(evenement, evenement2);

        doAnswer(invocation -> {

            Thread.currentThread().interrupt();

            // Confirmation laissée en attente.
            // Future.get() déclenchera InterruptedException.

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        try {

            outboxPublisher.publierEvenementsEnAttente();

            assertTrue(
                    Thread.currentThread().isInterrupted()
            );

            assertEvenementEnEchec(evenement, 1);

            assertEquals(
                    "Publication interrompue",
                    evenement.getLastError()
            );

            assertFalse(evenement2.estPublie());
            assertEquals(0, evenement2.getAttempts());

            verify(rabbitTemplate, times(1)).send(
                    eq(""),
                    eq(QUEUE),
                    any(Message.class),
                    any(CorrelationData.class)
            );

        } finally {

            // Nettoyer le statut d'interruption
            // pour ne pas perturber les autres tests.

            Thread.interrupted();
        }
    }

    // ==========================================
    // TEST 12 - Programmation du retry
    // ==========================================

    @Test
    void doitProgrammerNouvelleTentativeApresEchec() {

        preparerEvenements(evenement);

        doThrow(
                new AmqpException("Erreur réseau")
        ).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );

        LocalDateTime avant =
                LocalDateTime.now();

        outboxPublisher.publierEvenementsEnAttente();

        LocalDateTime apres =
                LocalDateTime.now();

        assertEvenementEnEchec(evenement, 1);

        assertFalse(
                evenement.getNextAttemptAt()
                        .isBefore(avant.plusSeconds(5))
        );

        assertFalse(
                evenement.getNextAttemptAt()
                        .isAfter(apres.plusSeconds(5))
        );
    }

    // ==========================================
    // Méthodes utilitaires
    // ==========================================

    private void preparerEvenements(
            OutboxEvent... evenements
    ) {

        when(outboxRepository.trouverEvenementsEnAttente(
                any(LocalDateTime.class)
        )).thenReturn(List.of(evenements));
    }

    private void simulerAck() {

        doAnswer(invocation -> {

            CorrelationData correlationData =
                    invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(
                            true,
                            null
                    )
            );

            return null;

        }).when(rabbitTemplate).send(
                eq(""),
                eq(QUEUE),
                any(Message.class),
                any(CorrelationData.class)
        );
    }

    private OutboxEvent creerEvenement(
            String eventId
    ) {

        return new OutboxEvent(
                eventId,
                TYPE,
                QUEUE,
                PAYLOAD.replace(EVENT_ID, eventId)
        );
    }

    private void assertEvenementEnEchec(
            OutboxEvent evenement,
            int nombreTentatives
    ) {

        assertFalse(evenement.estPublie());

        assertNull(evenement.getPublishedAt());

        assertEquals(
                nombreTentatives,
                evenement.getAttempts()
        );

        assertNotNull(evenement.getLastError());

        assertNotNull(evenement.getNextAttemptAt());
    }
}