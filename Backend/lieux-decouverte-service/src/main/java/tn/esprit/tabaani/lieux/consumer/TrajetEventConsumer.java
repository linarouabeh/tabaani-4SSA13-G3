
package tn.esprit.tabaani.lieux.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.services.OffreCovoiturageService;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(
        name = "a1.rabbitmq.enabled",
        havingValue = "true"
)
public class TrajetEventConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(
                    TrajetEventConsumer.class
            );

    private static final int MAX_TENTATIVES = 3;

    private final OffreCovoiturageService offreService;

    private final ObjectMapper objectMapper;

    public TrajetEventConsumer(
            OffreCovoiturageService offreService,
            ObjectMapper objectMapper
    ) {
        this.offreService = offreService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(
            id = "a1TrajetListener",
            queues = "${a1.rabbitmq.queue:trajet.evenements.v1}",
            containerFactory = "a1RabbitListenerContainerFactory"
    )
    public void recevoirEvenement(String message) {

        TrajetEvent event = deserialiser(message);

        for (int tentative = 1;
             tentative <= MAX_TENTATIVES;
             tentative++) {

            try {

                OffreCovoiturageService.ResultatTraitement resultat =
                        offreService.traiterEvenement(event);

                log.info(
                        "A1 - Traitement terminé : "
                                + "eventId={}, trajetId={}, "
                                + "type={}, version={}, resultat={}",
                        event.eventId(),
                        event.trajetId(),
                        event.eventType(),
                        event.version(),
                        resultat
                );

                return;

            } catch (IllegalArgumentException exception) {

                log.warn(
                        "A1 - Événement invalide : "
                                + "eventId={}, trajetId={}, erreur={}",
                        event.eventId(),
                        event.trajetId(),
                        exception.getMessage()
                );

                throw new AmqpRejectAndDontRequeueException(
                        "Événement A1 invalide.",
                        exception
                );

            } catch (AmqpRejectAndDontRequeueException exception) {

                throw exception;

            } catch (RuntimeException exception) {

                log.warn(
                        "A1 - Échec du traitement : "
                                + "eventId={}, trajetId={}, "
                                + "tentative={}/{}, erreur={}",
                        event.eventId(),
                        event.trajetId(),
                        tentative,
                        MAX_TENTATIVES,
                        exception.getMessage()
                );

                if (tentative == MAX_TENTATIVES) {

                    log.error(
                            "A1 - Échec définitif : eventId={}",
                            event.eventId(),
                            exception
                    );

                    throw new AmqpRejectAndDontRequeueException(
                            "Échec A1 après trois tentatives.",
                            exception
                    );
                }

                attendreAvantNouvelleTentative(tentative);
            }
        }
    }

    private TrajetEvent deserialiser(String message) {

        try {

            if (message == null || message.isBlank()) {

                throw new IllegalArgumentException(
                        "Message A1 vide."
                );
            }

            TrajetEvent event = objectMapper.readValue(
                    message,
                    TrajetEvent.class
            );

            if (event == null) {

                throw new IllegalArgumentException(
                        "Événement A1 nul."
                );
            }

            return event;

        } catch (JacksonException | IllegalArgumentException exception) {

            log.warn(
                    "A1 - Message JSON invalide : {}",
                    exception.getMessage()
            );

            throw new AmqpRejectAndDontRequeueException(
                    "Message JSON A1 invalide.",
                    exception
            );
        }
    }

    private void attendreAvantNouvelleTentative(
            int tentative
    ) {

        try {

            Thread.sleep(500L * tentative);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new AmqpRejectAndDontRequeueException(
                    "Traitement A1 interrompu.",
                    exception
            );
        }
    }
}
