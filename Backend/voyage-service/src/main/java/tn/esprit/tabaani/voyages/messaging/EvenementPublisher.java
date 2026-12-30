package tn.esprit.tabaani.voyages.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.voyages.config.RabbitMQConfig;

/** Publie un evenement JSON sur l'exchange tabaani.events. */
@Slf4j
@Component
public class EvenementPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public EvenementPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void publier(String routingKey, Object evenement) {
        try {
            String json = objectMapper.writeValueAsString(evenement);
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, json);
            log.info("[RabbitMQ] publie {} : {}", routingKey, json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Evenement impossible a convertir en JSON", e);
        }
    }
}
