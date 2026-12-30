package tn.esprit.awd.vehiclerental.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.core.Queue;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologie : exchange topic "tabaani.events" ; ce MS écoute caution + refund. */
@Configuration
@ConditionalOnProperty(name = "tabaani.integration.enabled", havingValue = "true")
public class RabbitConfig {

    @Bean org.springframework.amqp.rabbit.config.ContainerCustomizer<org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer> longHeaders() {
        return c -> c.setMessagePropertiesConverter(
                new org.springframework.amqp.rabbit.support.DefaultMessagePropertiesConverter(16384));
    }

    public static final String EXCHANGE = "tabaani.events";
    public static final String RK_DEPOSIT_REQUESTED = "deposit.requested";
    public static final String RK_DEPOSIT_SUCCEEDED = "deposit.succeeded";
    public static final String RK_DEPOSIT_FAILED = "deposit.failed";
    public static final String RK_DEPOSIT_REFUND_REQUESTED = "deposit.refund.requested";
    public static final String RK_DEPOSIT_REFUNDED = "deposit.refunded";
    public static final String RK_RENTAL_COMPLETED = "rental.completed";
    public static final String QUEUE_DEPOSIT_RESULTS = "rental.deposit-results";
    public static final String QUEUE_DEPOSIT_REFUNDED = "rental.deposit-refunded";

    @Bean TopicExchange tabaaniExchange() { return new TopicExchange(EXCHANGE, true, false); }

    @Bean Queue depositResultsQueue() { return QueueBuilder.durable(QUEUE_DEPOSIT_RESULTS).build(); }

    @Bean Binding bindSucceeded(Queue depositResultsQueue, TopicExchange tabaaniExchange) {
        return BindingBuilder.bind(depositResultsQueue).to(tabaaniExchange).with(RK_DEPOSIT_SUCCEEDED);
    }

    @Bean Binding bindFailed(Queue depositResultsQueue, TopicExchange tabaaniExchange) {
        return BindingBuilder.bind(depositResultsQueue).to(tabaaniExchange).with(RK_DEPOSIT_FAILED);
    }

    @Bean Queue depositRefundedQueue() { return QueueBuilder.durable(QUEUE_DEPOSIT_REFUNDED).build(); }

    @Bean Binding bindRefunded(Queue depositRefundedQueue, TopicExchange tabaaniExchange) {
        return BindingBuilder.bind(depositRefundedQueue).to(tabaaniExchange).with(RK_DEPOSIT_REFUNDED);
    }

    @Bean MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter c = new Jackson2JsonMessageConverter();
        DefaultJackson2JavaTypeMapper mapper = new DefaultJackson2JavaTypeMapper();
        mapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        mapper.setTrustedPackages("tn.esprit.awd.*");
        c.setJavaTypeMapper(mapper);
        return c;
    }

    @Bean Queue deadLetterQueue() { return new Queue("rental.dlq", true); }

    /** Après les tentatives : message conservé en DLQ, sans le jeton. */
    @Bean MessageRecoverer deadLetterRecoverer(RabbitTemplate rabbit) {
        return (message, cause) -> { org.slf4j.LoggerFactory.getLogger("DLQ").error("Message rejete", cause);
            message.getMessageProperties().getHeaders().remove("Authorization");
            rabbit.send("", "rental.dlq", message);
        };
    }
}
