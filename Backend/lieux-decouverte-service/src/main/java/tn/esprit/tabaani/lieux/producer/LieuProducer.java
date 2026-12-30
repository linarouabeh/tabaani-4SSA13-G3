package tn.esprit.tabaani.lieux.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import tools.jackson.databind.ObjectMapper;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.LieuSupprimeEvent;

@Service
public class LieuProducer {

    private static final Logger log =
            LoggerFactory.getLogger(LieuProducer.class);

    private final RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper;

    public LieuProducer(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    // ==========================================
    // Communication supplémentaire
    // Suppression d'un lieu
    // ==========================================

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void envoyerSuppression(
            LieuSupprimeEvent evenement
    ) {

        try {

            Message message = construireMessage(
                    evenement,
                    evenement.eventId(),
                    evenement.typeEvenement()
            );

            rabbitTemplate.send(
                    "",
                    RabbitMQConfig.LIEU_SUPPRIME_QUEUE,
                    message
            );

            log.info(
                    "SUPPRESSION LIEU - Envoi RabbitMQ effectué. "
                            + "EventId={}, LieuId={}",
                    evenement.eventId(),
                    evenement.lieuId()
            );

        } catch (RuntimeException e) {

            log.error(
                    "SUPPRESSION LIEU - Échec de publication RabbitMQ. "
                            + "EventId={}, LieuId={}",
                    evenement.eventId(),
                    evenement.lieuId(),
                    e
            );
        }
    }

    // ==========================================
    // Construction des messages JSON
    // ==========================================

    private Message construireMessage(
            Object evenement,
            String eventId,
            String typeEvenement
    ) {

        byte[] contenu =
                objectMapper.writeValueAsBytes(evenement);

        return MessageBuilder
                .withBody(contenu)
                .setContentType(
                        MessageProperties.CONTENT_TYPE_JSON
                )
                .setContentEncoding("UTF-8")
                .setDeliveryMode(
                        MessageDeliveryMode.PERSISTENT
                )
                .setMessageId(eventId)
                .setType(typeEvenement)
                .build();
    }
}