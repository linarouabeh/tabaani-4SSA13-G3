
package tn.esprit.tabaani.lieux.services;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.util.UUID;

@Service
public class VerrouA1Service {

    private static final int ESPACE_VERROU_EVENEMENT = 8001;

    private static final int ESPACE_VERROU_TRAJET = 8002;

    private final JdbcTemplate jdbcTemplate;

    public VerrouA1Service(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouillerEvenement(UUID eventId) {

        if (eventId == null) {
            throw new IllegalArgumentException(
                    "Identifiant de l'événement A1 invalide."
            );
        }

        acquerirVerrou(
                ESPACE_VERROU_EVENEMENT,
                eventId.hashCode()
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouillerTrajet(Long trajetId) {

        if (trajetId == null || trajetId <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant du trajet A1 invalide."
            );
        }

        acquerirVerrou(
                ESPACE_VERROU_TRAJET,
                Long.hashCode(trajetId)
        );
    }

    private void acquerirVerrou(
            int espace,
            int identifiant
    ) {

        jdbcTemplate.execute(
                (ConnectionCallback<Void>) connection -> {

                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         SELECT pg_advisory_xact_lock(?, ?)
                                         """)) {

                        statement.setInt(1, espace);
                        statement.setInt(2, identifiant);

                        statement.execute();
                    }

                    return null;
                }
        );
    }
}
