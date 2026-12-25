package tn.esprit.tabaani.lieux.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.TrajetAnnuleEvent;
import tn.esprit.tabaani.lieux.services.VisitePlanifieeService;

@Component
public class TrajetAnnuleConsumer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    TrajetAnnuleConsumer.class
            );

    private static final int MAX_TENTATIVES = 3;

    private static final long DELAI_INITIAL_MS = 500;

    private final VisitePlanifieeService visiteService;

    private final ObjectMapper objectMapper;

    public TrajetAnnuleConsumer(
            VisitePlanifieeService visiteService,
            ObjectMapper objectMapper
    ) {
        this.visiteService = visiteService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(
            queues = RabbitMQConfig.TRAJET_ANNULE_QUEUE
    )
    public void recevoirTrajetAnnule(String message) {

        TrajetAnnuleEvent event;

        // ==========================================
        // 1. Désérialisation et validation initiale
        // ==========================================

        try {

            if (message == null || message.isBlank()) {

                throw new IllegalArgumentException(
                        "Message vide."
                );
            }

            event = objectMapper.readValue(
                    message,
                    TrajetAnnuleEvent.class
            );

            if (event == null) {

                throw new IllegalArgumentException(
                        "Événement obligatoire."
                );
            }

        } catch (JacksonException | IllegalArgumentException e) {

            LOGGER.warn(
                    "F7 - Message JSON invalide : {}",
                    e.getMessage()
            );

            throw new AmqpRejectAndDontRequeueException(
                    "Message TrajetAnnule invalide.",
                    e
            );
        }

        // ==========================================
        // 2. Traitement métier avec retry limité
        // ==========================================

        for (int tentative = 1;
             tentative <= MAX_TENTATIVES;
             tentative++) {

            try {

                int nombreVisites =
                        visiteService.traiterTrajetAnnule(event);

                LOGGER.info(
                        "F7 - Événement {} traité. "
                                + "Trajet {}. "
                                + "{} visite(s) modifiée(s).",
                        event.eventId(),
                        event.trajetId(),
                        nombreVisites
                );

                return;

            } catch (IllegalArgumentException e) {

                // Erreur métier : aucun retry

                LOGGER.warn(
                        "F7 - Événement métier invalide : {}",
                        e.getMessage()
                );

                throw new AmqpRejectAndDontRequeueException(
                        "Événement TrajetAnnule invalide.",
                        e
                );

            } catch (AmqpRejectAndDontRequeueException e) {

                throw e;

            } catch (RuntimeException e) {

                // Erreur technique : retry limité

                LOGGER.warn(
                        "F7 - Échec technique. "
                                + "EventId : {}. "
                                + "Trajet : {}. "
                                + "Tentative {}/{}.",
                        event.eventId(),
                        event.trajetId(),
                        tentative,
                        MAX_TENTATIVES,
                        e
                );

                if (tentative == MAX_TENTATIVES) {

                    LOGGER.error(
                            "F7 - Échec définitif. "
                                    + "EventId : {}. "
                                    + "Rejet vers la DLQ.",
                            event.eventId(),
                            e
                    );

                    throw new AmqpRejectAndDontRequeueException(
                            "Échec F7 après trois tentatives.",
                            e
                    );
                }

                attendreAvantNouvelleTentative(tentative);
            }
        }
    }

    // ==========================================
    // 3. Délai entre les tentatives
    // ==========================================

    private void attendreAvantNouvelleTentative(
            int tentative
    ) {

        long delai = DELAI_INITIAL_MS * tentative;

        try {

            Thread.sleep(delai);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new AmqpRejectAndDontRequeueException(
                    "Traitement F7 interrompu.",
                    e
            );
        }
    }
}