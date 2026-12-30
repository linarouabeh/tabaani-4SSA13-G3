
package tn.esprit.tabaani.lieux.config;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(
        name = "a1.rabbitmq.enabled",
        havingValue = "true"
)
public class RabbitMQA1Config {

    public static final String A1_QUEUE =
            "trajet.evenements.v1";

    public static final String A1_DLQ =
            "trajet.evenements.v1.dlq";

    @Bean(
            name = "a1ConnectionFactory",
            defaultCandidate = false,
            destroyMethod = "destroy"
    )
    public CachingConnectionFactory a1ConnectionFactory(
            @Value("${a1.rabbitmq.host}") String host,
            @Value("${a1.rabbitmq.port:5672}") int port,
            @Value("${a1.rabbitmq.username}") String username,
            @Value("${a1.rabbitmq.password}") String password,
            @Value("${a1.rabbitmq.virtual-host:/}") String virtualHost
    ) {

        CachingConnectionFactory factory =
                new CachingConnectionFactory(host, port);

        factory.setUsername(username);
        factory.setPassword(password);
        factory.setVirtualHost(virtualHost);

        factory.setConnectionTimeout(5000);

        factory.setConnectionNameStrategy(
                connectionFactory ->
                        "lieux-decouverte-a1"
        );

        return factory;
    }

    @Bean(
            name = "a1RabbitListenerContainerFactory",
            defaultCandidate = false
    )
    public SimpleRabbitListenerContainerFactory
    a1RabbitListenerContainerFactory(

            @Qualifier("a1ConnectionFactory")
            CachingConnectionFactory connectionFactory,

            @Value("${a1.rabbitmq.listener.auto-startup:true}")
            boolean autoStartup
    ) {

        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();

        factory.setConnectionFactory(connectionFactory);

        factory.setAcknowledgeMode(AcknowledgeMode.AUTO);

        factory.setConcurrentConsumers(1);
        factory.setMaxConcurrentConsumers(1);

        factory.setPrefetchCount(1);

        factory.setDefaultRequeueRejected(false);

        factory.setMissingQueuesFatal(false);

        factory.setRecoveryInterval(5000L);

        factory.setAutoStartup(autoStartup);

        factory.setContainerCustomizer(
                container -> container.setAutoDeclare(false)
        );

        return factory;
    }
}
