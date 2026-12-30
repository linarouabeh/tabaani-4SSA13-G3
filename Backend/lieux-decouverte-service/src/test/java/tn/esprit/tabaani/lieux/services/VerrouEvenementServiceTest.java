package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessResourceFailureException;

import java.sql.Connection;
import java.sql.PreparedStatement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class VerrouEvenementServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private Connection connection;

    @Mock
    private PreparedStatement statement;

    private VerrouTrajetService service;

    @BeforeEach
    void setUp() {

        service = new VerrouTrajetService(
                jdbcTemplate
        );
    }

    // ==========================================
    // TEST 1 - Verrouillage EventId valide
    // ==========================================

    @Test
    void doitVerrouillerEvenementValide()
            throws Exception {

        preparerJdbc();

        String eventId = "EVT-F7-001";

        service.verrouillerEvenement(eventId);

        verify(connection).prepareStatement(
                contains("pg_advisory_xact_lock")
        );

        verify(statement).setInt(1, 7007);

        verify(statement).setInt(
                2,
                eventId.hashCode()
        );

        verify(statement).execute();

        verify(statement).close();
    }

    // ==========================================
    // TEST 2 - EventId null
    // ==========================================

    @Test
    void doitRefuserEventIdNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerEvenement(null)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // TEST 3 - EventId vide
    // ==========================================

    @Test
    void doitRefuserEventIdVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerEvenement("")
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // TEST 4 - EventId contenant des espaces
    // ==========================================

    @Test
    void doitRefuserEventIdBlanc() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerEvenement("   ")
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // TEST 5 - Cle deterministe
    // ==========================================

    @Test
    void doitUtiliserMemeClePourMemeEventId()
            throws Exception {

        preparerJdbc();

        String eventId = "EVT-F7-002";

        service.verrouillerEvenement(eventId);

        service.verrouillerEvenement(eventId);

        verify(statement, times(2))
                .setInt(1, 7007);

        verify(statement, times(2))
                .setInt(2, eventId.hashCode());

        verify(statement, times(2))
                .execute();
    }

    // ==========================================
    // TEST 6 - Erreur technique PostgreSQL
    // ==========================================

    @Test
    void doitPropagerErreurTechnique() {

        when(jdbcTemplate.execute(
                any(ConnectionCallback.class)
        )).thenThrow(
                new DataAccessResourceFailureException(
                        "PostgreSQL indisponible"
                )
        );

        assertThrows(
                DataAccessResourceFailureException.class,
                () -> service.verrouillerEvenement(
                        "EVT-F7-003"
                )
        );
    }

    // ==========================================
    // Configuration des mocks JDBC
    // ==========================================

    private void preparerJdbc()
            throws Exception {

        when(connection.prepareStatement(
                contains("pg_advisory_xact_lock")
        )).thenReturn(statement);

        when(jdbcTemplate.execute(
                any(ConnectionCallback.class)
        )).thenAnswer(invocation -> {

            ConnectionCallback<?> callback =
                    invocation.getArgument(0);

            return callback.doInConnection(connection);
        });
    }
}