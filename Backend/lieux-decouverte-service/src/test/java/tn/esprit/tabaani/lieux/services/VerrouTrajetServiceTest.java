package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.InOrder;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessResourceFailureException;

import java.sql.Connection;
import java.sql.PreparedStatement;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class VerrouTrajetServiceTest {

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
    // 1. Verrouillage d'un trajet valide
    // ==========================================

    @Test
    void doitVerrouillerTrajetValide()
            throws Exception {

        preparerJdbc();

        service.verrouillerTrajet(50L);

        verify(connection).prepareStatement(
                "SELECT pg_advisory_xact_lock(?)"
        );

        verify(statement).setLong(1, -50L);
        verify(statement).execute();
        verify(statement).close();
    }

    // ==========================================
    // 2. Identifiant null
    // ==========================================

    @Test
    void doitRefuserTrajetNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(null)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 3. Identifiant negatif
    // ==========================================

    @Test
    void doitRefuserTrajetNegatif() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(-50L)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 4. Identifiant egal a zero
    // ==========================================

    @Test
    void doitRefuserTrajetZero() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajet(0L)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 5. Verrouillage dans un ordre deterministe
    // ==========================================

    @Test
    void doitVerrouillerTrajetsDansOrdreCroissant()
            throws Exception {

        preparerJdbc();

        service.verrouillerTrajets(
                List.of(80L, 20L, 50L)
        );

        InOrder ordre = inOrder(statement);

        ordre.verify(statement).setLong(1, -20L);
        ordre.verify(statement).execute();

        ordre.verify(statement).setLong(1, -50L);
        ordre.verify(statement).execute();

        ordre.verify(statement).setLong(1, -80L);
        ordre.verify(statement).execute();

        verify(statement, times(3)).execute();
    }

    // ==========================================
    // 6. Suppression des doublons
    // ==========================================

    @Test
    void doitVerrouillerChaqueTrajetUneSeuleFois()
            throws Exception {

        preparerJdbc();

        service.verrouillerTrajets(
                List.of(50L, 20L, 50L, 20L)
        );

        verify(statement, times(1))
                .setLong(1, -20L);

        verify(statement, times(1))
                .setLong(1, -50L);

        verify(statement, times(2)).execute();
    }

    // ==========================================
    // 7. Collection null
    // ==========================================

    @Test
    void doitRefuserCollectionNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajets(null)
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 8. Collection vide
    // ==========================================

    @Test
    void doitRefuserCollectionVide() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajets(
                        Set.of()
                )
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 9. Collection contenant null
    // ==========================================

    @Test
    void doitRefuserCollectionAvecNull() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajets(
                        Arrays.asList(50L, null)
                )
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 10. Collection contenant un ID negatif
    // ==========================================

    @Test
    void doitRefuserCollectionAvecIdNegatif() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajets(
                        List.of(50L, -1L)
                )
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 11. Collection contenant zero
    // ==========================================

    @Test
    void doitRefuserCollectionAvecZero() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.verrouillerTrajets(
                        List.of(50L, 0L)
                )
        );

        verifyNoInteractions(jdbcTemplate);
    }

    // ==========================================
    // 12. Erreur technique PostgreSQL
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
                () -> service.verrouillerTrajet(50L)
        );
    }

    // ==========================================
    // Configuration des mocks JDBC
    // ==========================================

    private void preparerJdbc()
            throws Exception {

        when(connection.prepareStatement(
                "SELECT pg_advisory_xact_lock(?)"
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