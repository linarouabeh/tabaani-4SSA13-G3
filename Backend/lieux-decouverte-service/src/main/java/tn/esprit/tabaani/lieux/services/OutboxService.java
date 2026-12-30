package tn.esprit.tabaani.lieux.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.tabaani.lieux.entities.OutboxEvent;
import tn.esprit.tabaani.lieux.repositories.OutboxEventRepository;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxRepository;

    private final ObjectMapper objectMapper;

    public OutboxService(
            OutboxEventRepository outboxRepository,
            ObjectMapper objectMapper
    ) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enregistrerEvenement(
            String eventId,
            String typeEvenement,
            String routingKey,
            Object evenement
    ) {

        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException(
                    "Identifiant événement obligatoire"
            );
        }

        if (typeEvenement == null || typeEvenement.isBlank()) {
            throw new IllegalArgumentException(
                    "Type événement obligatoire"
            );
        }

        if (routingKey == null || routingKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Routing key obligatoire"
            );
        }

        if (evenement == null) {
            throw new IllegalArgumentException(
                    "Événement obligatoire"
            );
        }

        try {

            String payload = objectMapper.writeValueAsString(
                    evenement
            );

            OutboxEvent outboxEvent = new OutboxEvent(
                    eventId,
                    typeEvenement,
                    routingKey,
                    payload
            );

            outboxRepository.save(outboxEvent);

        } catch (JacksonException e) {

            throw new IllegalStateException(
                    "Impossible de sérialiser l'événement "
                            + eventId,
                    e
            );
        }
    }
}