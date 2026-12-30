package com.exemple.reclamation.event;

import com.exemple.reclamation.config.RabbitMQConfig;
import com.exemple.reclamation.entity.Reclamation;
import java.time.Instant;
import java.util.UUID;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class ReclamationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public ReclamationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void reclamationCreated(Reclamation reclamation) {
        publish(RabbitMQConfig.RECLAMATION_CREATED_QUEUE, "RECLAMATION_CREATED", reclamation);
    }

    public void reclamationStatusChanged(Reclamation reclamation) {
        publish(
                RabbitMQConfig.RECLAMATION_STATUS_CHANGED_QUEUE,
                "RECLAMATION_STATUS_CHANGED",
                reclamation);
    }

    public void reclamationDeleted(Reclamation reclamation) {
        publish(RabbitMQConfig.RECLAMATION_DELETED_QUEUE, "RECLAMATION_DELETED", reclamation);
    }

    private void publish(String queue, String eventType, Reclamation reclamation) {
        ReclamationEvent event = new ReclamationEvent(
                UUID.randomUUID(),
                eventType,
                reclamation.getId(),
                reclamation.getUtilisateurId(),
                reclamation.getStatutId(),
                reclamation.getReferenceType(),
                reclamation.getReferenceId(),
                Instant.now());
        rabbitTemplate.convertAndSend(queue, event);
    }
}
