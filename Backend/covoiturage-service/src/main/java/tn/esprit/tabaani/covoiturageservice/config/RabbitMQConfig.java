package tn.esprit.tabaani.covoiturageservice.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitMQConfig {

    public static final String TRAJET_QUEUE = "trajetQueue";
    public static final String EVENEMENTS = "trajet.evenements.v1";

    @Bean
    public Queue evenementsTrajet() {
        return new Queue(EVENEMENTS, true);
    }

    @Bean
    public Queue trajetQueue() {
        return new Queue(TRAJET_QUEUE, true);
    }
}
