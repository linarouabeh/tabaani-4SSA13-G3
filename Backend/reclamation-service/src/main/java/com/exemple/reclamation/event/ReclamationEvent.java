package com.exemple.reclamation.event;

import java.time.Instant;
import java.util.UUID;

public record ReclamationEvent(
        UUID eventId,
        String eventType,
        Long reclamationId,
        Long utilisateurId,
        Long statutId,
        String referenceType,
        Long referenceId,
        Instant occurredAt) {
}
