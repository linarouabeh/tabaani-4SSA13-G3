package tn.esprit.tabaani.lieux.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuration du Transactional Outbox.
 *
 * Active la publication automatique des événements
 * enregistrés dans PostgreSQL.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "outbox.publisher.enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OutboxConfig {
}