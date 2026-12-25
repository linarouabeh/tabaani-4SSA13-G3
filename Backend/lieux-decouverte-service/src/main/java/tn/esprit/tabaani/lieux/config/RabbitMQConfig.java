package tn.esprit.tabaani.lieux.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Communication supplémentaire - Suppression
    public static final String LIEU_SUPPRIME_QUEUE =
            "lieuSupprimeQueue";

    // F5 - Signalement d'une photo
    public static final String PHOTO_SIGNALEE_QUEUE =
            "photoSignaleeQueue";

    // F5 - Dead Letter Queue
    public static final String PHOTO_SIGNALEE_DLQ =
            "photoSignaleeQueue.dlq";

    // F6 - Fermeture temporaire d'un lieu
    public static final String LIEU_FERME_QUEUE =
            "lieuFermeQueue";

    // F7 - Annulation d'un covoiturage
    public static final String TRAJET_ANNULE_QUEUE =
            "trajetAnnuleQueue";

    // F7 - Dead Letter Queue
    public static final String TRAJET_ANNULE_DLQ =
            "trajetAnnuleQueue.dlq";

    @Bean
    public Queue lieuSupprimeQueue() {
        return QueueBuilder
                .durable(LIEU_SUPPRIME_QUEUE)
                .build();
    }

    @Bean
    public Queue photoSignaleeQueue() {
        return QueueBuilder
                .durable(PHOTO_SIGNALEE_QUEUE)
                .build();
    }

    @Bean
    public Queue photoSignaleeDlq() {
        return QueueBuilder
                .durable(PHOTO_SIGNALEE_DLQ)
                .build();
    }

    @Bean
    public Queue lieuFermeQueue() {
        return QueueBuilder
                .durable(LIEU_FERME_QUEUE)
                .build();
    }

    @Bean
    public Queue trajetAnnuleQueue() {
        return QueueBuilder
                .durable(TRAJET_ANNULE_QUEUE)
                .build();
    }

    @Bean
    public Queue trajetAnnuleDlq() {
        return QueueBuilder
                .durable(TRAJET_ANNULE_DLQ)
                .build();
    }
}