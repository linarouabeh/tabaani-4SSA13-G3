package com.exemple.reclamation.config;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String RECLAMATION_CREATED_QUEUE = "orchestrateur.reclamation.created";
    public static final String RECLAMATION_STATUS_CHANGED_QUEUE =
            "orchestrateur.reclamation.status-changed";
    public static final String RECLAMATION_DELETED_QUEUE = "orchestrateur.reclamation.deleted";

    @Bean
    public Queue reclamationCreatedQueue() {
        return new Queue(RECLAMATION_CREATED_QUEUE, true);
    }

    @Bean
    public Queue reclamationStatusChangedQueue() {
        return new Queue(RECLAMATION_STATUS_CHANGED_QUEUE, true);
    }

    @Bean
    public Queue reclamationDeletedQueue() {
        return new Queue(RECLAMATION_DELETED_QUEUE, true);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
