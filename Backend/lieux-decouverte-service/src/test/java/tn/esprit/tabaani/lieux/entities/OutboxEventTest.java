package tn.esprit.tabaani.lieux.entities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class OutboxEventTest {

    private OutboxEvent evenement;

    private static final String EVENT_ID =
            "outbox-event-test-001";

    private static final String TYPE =
            "LIEU_FERME_TEMPORAIREMENT";

    private static final String QUEUE =
            "lieuFermeQueue";

    private static final String PAYLOAD = """
            {
                "eventId": "outbox-event-test-001",
                "lieuId": 2
            }
            """;

    @BeforeEach
    void setUp() {

        evenement = new OutboxEvent(
                EVENT_ID,
                TYPE,
                QUEUE,
                PAYLOAD
        );
    }

    // ==========================================
    // TEST 1 - Initialisation des données
    // ==========================================

    @Test
    void doitInitialiserDonneesEvenement() {

        assertEquals(EVENT_ID, evenement.getEventId());

        assertEquals(TYPE, evenement.getTypeEvenement());

        assertEquals(QUEUE, evenement.getRoutingKey());

        assertEquals(PAYLOAD, evenement.getPayload());

        assertNotNull(evenement.getCreatedAt());
    }

    // ==========================================
    // TEST 2 - Etat initial en attente
    // ==========================================

    @Test
    void doitInitialiserEvenementEnAttente() {

        assertFalse(evenement.estPublie());

        assertNull(evenement.getPublishedAt());

        assertNull(evenement.getLastError());

        assertEquals(0, evenement.getAttempts());

        assertEquals(
                evenement.getCreatedAt(),
                evenement.getNextAttemptAt()
        );
    }

    // ==========================================
    // TEST 3 - Publication réussie
    // ==========================================

    @Test
    void doitMarquerEvenementPublie() {

        evenement.marquerPublie();

        assertTrue(evenement.estPublie());

        assertNotNull(evenement.getPublishedAt());

        assertEquals(1, evenement.getAttempts());

        assertNull(evenement.getLastError());
    }

    // ==========================================
    // TEST 4 - Premier échec
    // ==========================================

    @Test
    void doitEnregistrerPremierEchec() {

        evenement.enregistrerEchec(
                "RabbitMQ indisponible"
        );

        assertFalse(evenement.estPublie());

        assertNull(evenement.getPublishedAt());

        assertEquals(1, evenement.getAttempts());

        assertEquals(
                "RabbitMQ indisponible",
                evenement.getLastError()
        );
    }

    // ==========================================
    // TEST 5 - Premier retry après 5 secondes
    // ==========================================

    @Test
    void doitProgrammerPremierRetryApres5Secondes() {

        verifierDelaiRetry(5);
    }

    // ==========================================
    // TEST 6 - Deuxième retry après 10 secondes
    // ==========================================

    @Test
    void doitProgrammerDeuxiemeRetryApres10Secondes() {

        evenement.enregistrerEchec("Premier échec");

        verifierDelaiRetry(10);

        assertEquals(2, evenement.getAttempts());
    }

    // ==========================================
    // TEST 7 - Augmentation progressive du délai
    // ==========================================

    @Test
    void doitAppliquerExponentialBackoff() {

        long[] delaisAttendus = {
                5, 10, 20, 40, 80, 160, 300
        };

        for (long delai : delaisAttendus) {

            verifierDelaiRetry(delai);
        }

        assertEquals(
                delaisAttendus.length,
                evenement.getAttempts()
        );

        assertFalse(evenement.estPublie());
    }

    // ==========================================
    // TEST 8 - Délai maximal de 300 secondes
    // ==========================================

    @Test
    void doitLimiterDelaiRetryA300Secondes() {

        for (int i = 0; i < 20; i++) {

            evenement.enregistrerEchec(
                    "Erreur RabbitMQ"
            );
        }

        verifierDelaiRetry(300);

        assertEquals(21, evenement.getAttempts());

        assertFalse(evenement.estPublie());
    }

    // ==========================================
    // TEST 9 - Message d'erreur nul
    // ==========================================

    @Test
    void doitGererMessageErreurNull() {

        evenement.enregistrerEchec(null);

        assertEquals(
                "Erreur inconnue",
                evenement.getLastError()
        );

        assertEquals(1, evenement.getAttempts());
    }

    // ==========================================
    // TEST 10 - Message d'erreur trop long
    // ==========================================

    @Test
    void doitLimiterMessageErreurA1000Caracteres() {

        String erreurLongue = "A".repeat(1500);

        evenement.enregistrerEchec(erreurLongue);

        assertEquals(
                1000,
                evenement.getLastError().length()
        );

        assertEquals(
                erreurLongue.substring(0, 1000),
                evenement.getLastError()
        );
    }

    // ==========================================
    // TEST 11 - Publication après plusieurs échecs
    // ==========================================

    @Test
    void doitMarquerPublieApresPlusieursEchecs() {

        evenement.enregistrerEchec("Erreur 1");

        evenement.enregistrerEchec("Erreur 2");

        evenement.enregistrerEchec("Erreur 3");

        assertFalse(evenement.estPublie());

        assertEquals(3, evenement.getAttempts());

        evenement.marquerPublie();

        assertTrue(evenement.estPublie());

        assertNotNull(evenement.getPublishedAt());

        assertEquals(4, evenement.getAttempts());

        assertNull(evenement.getLastError());
    }

    // ==========================================
    // TEST 12 - Conservation des données métier
    // ==========================================

    @Test
    void doitConserverDonneesApresEchecsEtPublication() {

        LocalDateTime dateCreation =
                evenement.getCreatedAt();

        evenement.enregistrerEchec("Erreur 1");

        evenement.enregistrerEchec("Erreur 2");

        evenement.marquerPublie();

        assertEquals(EVENT_ID, evenement.getEventId());

        assertEquals(TYPE, evenement.getTypeEvenement());

        assertEquals(QUEUE, evenement.getRoutingKey());

        assertEquals(PAYLOAD, evenement.getPayload());

        assertEquals(
                dateCreation,
                evenement.getCreatedAt()
        );
    }

    // ==========================================
    // Méthode utilitaire
    // ==========================================

    private void verifierDelaiRetry(
            long delaiSecondes
    ) {

        LocalDateTime avant =
                LocalDateTime.now();

        evenement.enregistrerEchec(
                "Erreur RabbitMQ"
        );

        LocalDateTime apres =
                LocalDateTime.now();

        LocalDateTime prochaineTentative =
                evenement.getNextAttemptAt();

        assertNotNull(prochaineTentative);

        assertFalse(
                prochaineTentative.isBefore(
                        avant.plusSeconds(delaiSecondes)
                )
        );

        assertFalse(
                prochaineTentative.isAfter(
                        apres.plusSeconds(delaiSecondes)
                )
        );
    }
}