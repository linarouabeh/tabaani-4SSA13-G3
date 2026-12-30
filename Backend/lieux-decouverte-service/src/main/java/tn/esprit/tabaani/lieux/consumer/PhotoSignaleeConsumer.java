package tn.esprit.tabaani.lieux.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.JacksonException;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.PhotoSignaleeEvent;
import tn.esprit.tabaani.lieux.services.ModerationPhotoService;

@Component
public class PhotoSignaleeConsumer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    PhotoSignaleeConsumer.class
            );

    private static final int MAX_TENTATIVES = 3;

    private static final long DELAI_INITIAL_MS = 500;

    private final ObjectMapper objectMapper;

    private final ModerationPhotoService moderationService;

    public PhotoSignaleeConsumer(
            ObjectMapper objectMapper,
            ModerationPhotoService moderationService
    ) {
        this.objectMapper = objectMapper;
        this.moderationService = moderationService;
    }

    @RabbitListener(
            queues = RabbitMQConfig.PHOTO_SIGNALEE_QUEUE
    )
    public void recevoirPhotoSignalee(String message) {

        PhotoSignaleeEvent event;

        // 1. Désérialisation et validation initiale
        try {

            if (message == null || message.isBlank()) {
                throw new IllegalArgumentException(
                        "Message vide"
                );
            }

            event = objectMapper.readValue(
                    message,
                    PhotoSignaleeEvent.class
            );

            if (event == null) {
                throw new IllegalArgumentException(
                        "Événement obligatoire"
                );
            }

        } catch (JacksonException | IllegalArgumentException e) {

            LOGGER.warn(
                    "F5 - Message JSON invalide : {}",
                    e.getMessage()
            );

            throw new AmqpRejectAndDontRequeueException(
                    "Événement PHOTO_SIGNALEE invalide",
                    e
            );
        }

        // 2. Traitement métier avec tentatives limitées
        for (int tentative = 1;
             tentative <= MAX_TENTATIVES;
             tentative++) {

            try {

                boolean nouveauSignalement =
                        moderationService
                                .traiterPhotoSignalee(event);

                if (nouveauSignalement) {

                    LOGGER.info(
                            "F5 - Photo {} signalée. "
                                    + "Réclamation {} enregistrée.",
                            event.photoId(),
                            event.reclamationId()
                    );

                } else {

                    LOGGER.info(
                            "F5 - Signalement déjà traité. "
                                    + "Réclamation {} ignorée.",
                            event.reclamationId()
                    );
                }

                return;

            } catch (IllegalArgumentException e) {

                // Erreur métier : aucune nouvelle tentative
                LOGGER.warn(
                        "F5 - Événement métier invalide : {}",
                        e.getMessage()
                );

                throw new AmqpRejectAndDontRequeueException(
                        "Événement PHOTO_SIGNALEE invalide",
                        e
                );

            } catch (AmqpRejectAndDontRequeueException e) {

                throw e;

            } catch (RuntimeException e) {

                // Erreur technique
                LOGGER.warn(
                        "F5 - Échec technique. "
                                + "EventId : {}. Tentative {}/{}.",
                        event.eventId(),
                        tentative,
                        MAX_TENTATIVES,
                        e
                );

                if (tentative == MAX_TENTATIVES) {

                    LOGGER.error(
                            "F5 - Échec définitif. "
                                    + "EventId : {}. "
                                    + "Rejet vers la DLQ.",
                            event.eventId(),
                            e
                    );

                    throw new AmqpRejectAndDontRequeueException(
                            "Échec F5 après trois tentatives",
                            e
                    );
                }

                attendreAvantNouvelleTentative(tentative);
            }
        }
    }

    private void attendreAvantNouvelleTentative(
            int tentative
    ) {

        long delai = DELAI_INITIAL_MS * tentative;

        try {

            Thread.sleep(delai);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new AmqpRejectAndDontRequeueException(
                    "Traitement F5 interrompu",
                    e
            );
        }
    }
}