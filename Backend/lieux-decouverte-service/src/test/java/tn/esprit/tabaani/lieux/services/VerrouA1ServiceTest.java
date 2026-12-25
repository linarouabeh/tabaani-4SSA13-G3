
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class VerrouA1ServiceTest {

    private JdbcTemplate jdbcTemplate;
    private Connection connection;
    private PreparedStatement statement;

    private VerrouA1Service service;

    @BeforeEach
    void initialiser() throws SQLException {

        jdbcTemplate = mock(JdbcTemplate.class);

        connection = mock(Connection.class);

        statement = mock(PreparedStatement.class);

        service = new VerrouA1Service(jdbcTemplate);

        when(connection.prepareStatement(anyString()))
                .thenReturn(statement);

        doAnswer(invocation -> {

            ConnectionCallback<?> callback =
                    invocation.getArgument(0);

            return callback.doInConnection(connection);

        }).when(jdbcTemplate)
                .execute(any(ConnectionCallback.class));
    }

    // ==========================================
    // Verrouillage par EventId
    // ==========================================

    @Test
    void verrouEvenementValide() throws SQLException {

        UUID eventId = UUID.randomUUID();

        service.verrouillerEvenement(eventId);

        verify(statement).setInt(1, 8001);

        verify(statement).setInt(
                2, eventId.hashCode()
        );

        verify(statement).execute();
    }

    @Test
    void eventIdNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerEvenement(null)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void memeEventIdMemeCle() throws SQLException {

        UUID eventId = UUID.randomUUID();

        service.verrouillerEvenement(eventId);

        service.verrouillerEvenement(eventId);

        verify(statement, times(2))
                .setInt(1, 8001);

        verify(statement, times(2))
                .setInt(2, eventId.hashCode());
    }

    @Test
    void eventIdsDistinctsClesDistinctes()
            throws SQLException {

        UUID premier = new UUID(0L, 1L);

        UUID second = new UUID(0L, 2L);

        service.verrouillerEvenement(premier);

        service.verrouillerEvenement(second);

        verify(statement)
                .setInt(2, premier.hashCode());

        verify(statement)
                .setInt(2, second.hashCode());

        assertNotEquals(
                premier.hashCode(),
                second.hashCode()
        );
    }

    // ==========================================
    // Verrouillage par trajet
    // ==========================================

    @Test
    void verrouTrajetValide() throws SQLException {

        service.verrouillerTrajet(42L);

        verify(statement).setInt(1, 8002);

        verify(statement)
                .setInt(2, Long.hashCode(42L));

        verify(statement).execute();
    }

    @Test
    void trajetNullRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(null)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void trajetZeroRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(0L)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void trajetNegatifRefuse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(-42L)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    void grandIdentifiantTrajetAccepte()
            throws SQLException {

        Long trajetId = Long.MAX_VALUE;

        service.verrouillerTrajet(trajetId);

        verify(statement).setInt(1, 8002);

        verify(statement)
                .setInt(2, Long.hashCode(trajetId));

        verify(statement).execute();
    }

    @Test
    void memeTrajetMemeCle() throws SQLException {

        service.verrouillerTrajet(42L);

        service.verrouillerTrajet(42L);

        verify(statement, times(2))
                .setInt(1, 8002);

        verify(statement, times(2))
                .setInt(2, Long.hashCode(42L));
    }

    @Test
    void trajetsDistinctsClesDistinctes()
            throws SQLException {

        service.verrouillerTrajet(42L);

        service.verrouillerTrajet(43L);

        verify(statement)
                .setInt(2, Long.hashCode(42L));

        verify(statement)
                .setInt(2, Long.hashCode(43L));
    }

    // ==========================================
    // Isolation des espaces de verrouillage
    // ==========================================

    @Test
    void espacesEvenementEtTrajetDistincts()
            throws SQLException {

        UUID eventId = new UUID(0L, 42L);

        service.verrouillerEvenement(eventId);

        service.verrouillerTrajet(42L);

        verify(statement).setInt(1, 8001);

        verify(statement).setInt(1, 8002);

        verify(statement, times(2)).execute();
    }

    @Test
    void collisionHashEntreEspacesSansConfusion()
            throws SQLException {

        UUID eventId = new UUID(0L, 42L);

        Long trajetId = 42L;

        assertEquals(
                eventId.hashCode(),
                Long.hashCode(trajetId)
        );

        service.verrouillerEvenement(eventId);

        service.verrouillerTrajet(trajetId);

        InOrder ordre = inOrder(statement);

        ordre.verify(statement).setInt(1, 8001);
        ordre.verify(statement).setInt(2, 42);
        ordre.verify(statement).execute();
        ordre.verify(statement).close();

        ordre.verify(statement).setInt(1, 8002);
        ordre.verify(statement).setInt(2, 42);
        ordre.verify(statement).execute();
        ordre.verify(statement).close();
    }

    // ==========================================
    // Verification SQL et ressources
    // ==========================================

    @Test
    void requetePostgreSQLCorrecte()
            throws SQLException {

        service.verrouillerTrajet(42L);

        ArgumentCaptor<String> captor =
                ArgumentCaptor.forClass(String.class);

        verify(connection)
                .prepareStatement(captor.capture());

        assertEquals(
                "SELECT pg_advisory_xact_lock(?, ?)",
                captor.getValue().trim()
        );
    }

    @Test
    void ordreExecutionSQLCorrect()
            throws SQLException {

        service.verrouillerTrajet(42L);

        InOrder ordre = inOrder(
                connection,
                statement
        );

        ordre.verify(connection)
                .prepareStatement(anyString());

        ordre.verify(statement)
                .setInt(1, 8002);

        ordre.verify(statement)
                .setInt(2, Long.hashCode(42L));

        ordre.verify(statement).execute();

        ordre.verify(statement).close();
    }

    @Test
    void statementFermeApresExecution()
            throws SQLException {

        service.verrouillerTrajet(42L);

        verify(statement).close();
    }

    @Test
    void statementFermeMemeEnCasErreur()
            throws SQLException {

        when(statement.execute())
                .thenThrow(new IllegalStateException(
                        "Erreur de verrouillage"
                ));

        assertThrows(
                IllegalStateException.class,
                () -> service.verrouillerTrajet(42L)
        );

        verify(statement).close();
    }

    @Test
    void erreurJdbcPropagee() {

        doThrow(new IllegalStateException(
                "PostgreSQL indisponible"
        )).when(jdbcTemplate)
                .execute(any(ConnectionCallback.class));

        assertThrows(
                IllegalStateException.class,
                () -> service.verrouillerEvenement(
                        UUID.randomUUID()
                )
        );

        verifyNoInteractions(statement);
    }
}
