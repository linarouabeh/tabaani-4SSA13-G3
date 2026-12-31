package tn.esprit.tabaani.covoiturageservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import static tn.esprit.tabaani.covoiturageservice.config.RabbitMQConfig.TRAJET_QUEUE;

@Component
public class TrajetProducer {

    private static final Logger log = LoggerFactory.getLogger(TrajetProducer.class);
    private final RabbitTemplate rabbitTemplate;

    public TrajetProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publier(String depart, String destination) {
        String message = "Nouveau trajet disponible : " + depart + " vers " + destination;
        try {
            rabbitTemplate.convertAndSend(TRAJET_QUEUE, message);
            log.info("Publication envoyée vers {} : {}", TRAJET_QUEUE, message);
        } catch (AmqpException ex) {
            log.error("Trajet enregistré, échec de publication vers {} : {}", TRAJET_QUEUE, message, ex);
        }
    }
}
