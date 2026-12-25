package tn.esprit.tabaani.lieux.services;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.util.Collection;

@Service
public class VerrouTrajetService {

    private static final int ESPACE_VERROU_EVENEMENT = 7007;

    private final JdbcTemplate jdbcTemplate;

    public VerrouTrajetService(
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // ==========================================
    // F7 - Verrouiller un evenement
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouillerEvenement(String eventId) {

        if (eventId == null || eventId.isBlank()) {

            throw new IllegalArgumentException(
                    "Identifiant de l'evenement invalide."
            );
        }

        jdbcTemplate.execute(
                (ConnectionCallback<Void>) connection -> {

                    try (PreparedStatement statement =
                                 connection.prepareStatement(
                                         """
                                         SELECT pg_advisory_xact_lock(
                                             ?, ?
                                         )
                                         """
                                 )) {

                        statement.setInt(
                                1,
                                ESPACE_VERROU_EVENEMENT
                        );

                        statement.setInt(
                                2,
                                eventId.hashCode()
                        );

                        statement.execute();
                    }

                    return null;
                }
        );
    }

    // ==========================================
    // Verrouiller un trajet dans PostgreSQL
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouillerTrajet(Long trajetId) {

        if (trajetId == null || trajetId <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant du trajet invalide."
            );
        }

        acquerirVerrou(trajetId);
    }

    // ==========================================
    // Verrouiller plusieurs trajets
    // dans un ordre deterministe
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouillerTrajets(
            Collection<Long> trajetIds
    ) {

        if (trajetIds == null
                || trajetIds.isEmpty()
                || trajetIds.stream().anyMatch(
                id -> id == null || id <= 0
        )) {

            throw new IllegalArgumentException(
                    "Identifiants des trajets invalides."
            );
        }

        trajetIds.stream()
                .distinct()
                .sorted()
                .forEach(this::acquerirVerrou);
    }

    // ==========================================
    // Verrou transactionnel PostgreSQL
    // ==========================================

    private void acquerirVerrou(Long trajetId) {

        jdbcTemplate.execute(
                (ConnectionCallback<Void>) connection -> {

                    try (PreparedStatement statement =
                                 connection.prepareStatement(
                                         "SELECT pg_advisory_xact_lock(?)"
                                 )) {

                        statement.setLong(1, -trajetId);

                        statement.execute();
                    }

                    return null;
                }
        );
    }
}