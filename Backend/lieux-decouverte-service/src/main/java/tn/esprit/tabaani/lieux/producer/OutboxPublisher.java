package tn.esprit.tabaani.lieux.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.tabaani.lieux.entities.OutboxEvent;
import tn.esprit.tabaani.lieux.repositories.OutboxEventRepository;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(OutboxPublisher.class);

    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final OutboxEventRepository outboxRepository;

    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(
            OutboxEventRepository outboxRepository,
            RabbitTemplate rabbitTemplate
    ) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(
            fixedDelayString =
                    "${outbox.publisher.delay-ms:3000}"
    )
    @Transactional
    public void publierEvenementsEnAttente() {

        List<OutboxEvent> evenements =
                outboxRepository.trouverEvenementsEnAttente(
                        LocalDateTime.now()
                );

        for (OutboxEvent evenement : evenements) {

            try {

                publierEvenement(evenement);

                evenement.marquerPublie();

                LOGGER.info(
                        "OUTBOX - Événement {} publié. "
                                + "Type : {}. Queue : {}.",
                        evenement.getEventId(),
                        evenement.getTypeEvenement(),
                        evenement.getRoutingKey()
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                evenement.enregistrerEchec(
                        "Publication interrompue"
                );

                LOGGER.warn(
                        "OUTBOX - Publication interrompue : {}",
                        evenement.getEventId()
                );

                break;

            } catch (Exception e) {

                evenement.enregistrerEchec(
                        e.getMessage()
                );

                LOGGER.warn(
                        "OUTBOX - Échec de publication. "
                                + "EventId : {}. "
                                + "Tentative : {}. "
                                + "Prochaine tentative : {}.",
                        evenement.getEventId(),
                        evenement.getAttempts(),
                        evenement.getNextAttemptAt(),
                        e
                );
            }
        }
    }

    private void publierEvenement(
            OutboxEvent evenement
    ) throws Exception {

        Message message = MessageBuilder
                .withBody(
                        evenement.getPayload().getBytes(
                                StandardCharsets.UTF_8
                        )
                )
                .setContentType(
                        MessageProperties.CONTENT_TYPE_JSON
                )
                .setContentEncoding("UTF-8")
                .setDeliveryMode(
                        MessageDeliveryMode.PERSISTENT
                )
                .setMessageId(evenement.getEventId())
                .setType(evenement.getTypeEvenement())
                .build();

        CorrelationData correlationData =
                new CorrelationData();

        rabbitTemplate.send(
                "",
                evenement.getRoutingKey(),
                message,
                correlationData
        );

        CorrelationData.Confirm confirmation =
                correlationData.getFuture().get(
                        CONFIRM_TIMEOUT_SECONDS,
                        TimeUnit.SECONDS
                );

        if (!confirmation.isAck()) {

            throw new IllegalStateException(
                    "Publication refusée par RabbitMQ : "
                            + confirmation.getReason()
            );
        }

        if (correlationData.getReturned() != null) {

            throw new IllegalStateException(
                    "Message non routé : "
                            + correlationData
                            .getReturned()
                            .getReplyText()
            );
        }
    }
}