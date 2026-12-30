package tn.esprit.tabaani.voyages.producer;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class EtapeProducer {
    private final RabbitTemplate rabbitTemplate;

    public EtapeProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend("lieuQueue", message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}