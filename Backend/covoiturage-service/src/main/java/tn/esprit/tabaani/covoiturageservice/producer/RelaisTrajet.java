package tn.esprit.tabaani.covoiturageservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetOutboxRepository;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static tn.esprit.tabaani.covoiturageservice.config.RabbitMQConfig.EVENEMENTS;

@Component
@ConditionalOnProperty(name = "tabaani.outbox.active", matchIfMissing = true)
public class RelaisTrajet {

    private static final Logger log = LoggerFactory.getLogger(RelaisTrajet.class);
    private final TrajetOutboxRepository repository;
    private final RabbitTemplate rabbit;

    public RelaisTrajet(TrajetOutboxRepository repository, RabbitTemplate rabbit) {
        this.repository = repository;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${tabaani.outbox.delai-ms:3000}")
    public void publier() {
        for (var ligne : repository.findTop50ByOrderByIdAsc()) {
            var message = MessageBuilder.withBody(ligne.getPayload().getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
            var correlation = new CorrelationData();
            try {
                rabbit.send("", EVENEMENTS, message, correlation);
                var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirmation.ack() || correlation.getReturned() != null) {
                    log.warn("Publication refusée ou non routée, version {} conservée", ligne.getId());
                    return;
                }
                repository.deleteById(ligne.getId());
                log.info("Publication confirmée par RabbitMQ vers {}, version {}", EVENEMENTS, ligne.getId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("Nouvelle tentative prévue pour la version {} : {}", ligne.getId(), ex.toString());
                return;
            }
        }
    }
}
