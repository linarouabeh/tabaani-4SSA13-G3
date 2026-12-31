package tn.esprit.marketplace.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    public static final String EXCHANGE = "esprit.events";
    public static final String PAYMENT_QUEUE = "marketplace.payment";
    public static final String TRIP_QUEUE = "marketplace.trip";
    public static final String CLAIM_QUEUE = "marketplace.claim";

    @Bean TopicExchange exchange() { return new TopicExchange(EXCHANGE); }

    @Bean Queue paymentQueue() { return new Queue(PAYMENT_QUEUE, true); }
    @Bean Queue tripQueue() { return new Queue(TRIP_QUEUE, true); }
    @Bean Queue claimQueue() { return new Queue(CLAIM_QUEUE, true); }

    @Bean Binding paymentBinding() {
        return BindingBuilder.bind(paymentQueue()).to(exchange()).with("payment.*");
    }
    @Bean Binding tripBinding() {
        return BindingBuilder.bind(tripQueue()).to(exchange()).with("trip.cancelled");
    }
    @Bean Binding claimBinding() {
        return BindingBuilder.bind(claimQueue()).to(exchange()).with("claim.resolved");
    }

    // Si JacksonJsonMessageConverter n'est pas reconnu : utiliser Jackson2JsonMessageConverter
    @Bean MessageConverter messageConverter() { return new JacksonJsonMessageConverter(); }
}
