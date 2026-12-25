package tn.esprit.tabaani.lieux.services;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.config.RabbitMQConfig;
import tn.esprit.tabaani.lieux.dto.LieuFermeEvent;
import tn.esprit.tabaani.lieux.entities.FermetureLieu;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.repositories.FermetureLieuRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class FermetureLieuServiceTest {

    @Mock
    private FermetureLieuRepository fermetureLieuRepository;

    @Mock
    private ILieuService lieuService;

    @Mock
    private EntityManager entityManager;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private FermetureLieuService fermetureService;

    private Lieu lieu;
    private FermetureLieu fermeture;

    private LocalDateTime debut;
    private LocalDateTime fin;

    private FermetureLieuService.Demande demande;

    @BeforeEach
    void setUp() {

        lieu = new Lieu();
        lieu.setId(2L);
        lieu.setNom("Musée du Bardo");

        debut = LocalDateTime.of(2027, 1, 10, 8, 0);
        fin = debut.plusHours(8);

        fermeture = new FermetureLieu();
        fermeture.setId(100L);
        fermeture.setLieu(lieu);
        fermeture.setDateDebut(debut);
        fermeture.setDateFin(fin);
        fermeture.setMotif("Travaux de maintenance");

        demande = new FermetureLieuService.Demande(
                debut,
                fin,
                "Travaux de maintenance"
        );
    }

    // TEST 1 - Création valide

    @Test
    void doitCreerFermetureValide() {

        preparerCreationValide();

        FermetureLieuService.Resultat resultat =
                fermetureService.ajouterFermeture(2L, demande);

        assertEquals(100L, resultat.id());
        assertEquals(2L, resultat.lieuId());
        assertEquals("Musée du Bardo", resultat.nomLieu());
        assertEquals(debut, resultat.dateDebut());
        assertEquals(fin, resultat.dateFin());
        assertEquals("Travaux de maintenance", resultat.motif());

        verify(entityManager).find(
                Lieu.class,
                2L,
                LockModeType.PESSIMISTIC_WRITE
        );

        verify(fermetureLieuRepository)
                .compterFermetures(2L, debut, fin);

        verify(fermetureLieuRepository)
                .save(any(FermetureLieu.class));

        verify(outboxService).enregistrerEvenement(
                anyString(),
                eq("LIEU_FERME_TEMPORAIREMENT"),
                eq(RabbitMQConfig.LIEU_FERME_QUEUE),
                any(LieuFermeEvent.class)
        );
    }

    // TEST 2 - Contenu de l'événement Outbox

    @Test
    void doitEnregistrerEvenementLieuFermeDansOutbox() {

        preparerCreationValide();

        fermetureService.ajouterFermeture(2L, demande);

        ArgumentCaptor<LieuFermeEvent> captor =
                ArgumentCaptor.forClass(LieuFermeEvent.class);

        ArgumentCaptor<String> eventIdCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(outboxService).enregistrerEvenement(
                eventIdCaptor.capture(),
                eq("LIEU_FERME_TEMPORAIREMENT"),
                eq(RabbitMQConfig.LIEU_FERME_QUEUE),
                captor.capture()
        );

        LieuFermeEvent evenement = captor.getValue();

        assertNotNull(evenement.eventId());
        assertFalse(evenement.eventId().isBlank());

        assertEquals(
                eventIdCaptor.getValue(),
                evenement.eventId()
        );

        assertEquals(
                "LIEU_FERME_TEMPORAIREMENT",
                evenement.typeEvenement()
        );

        assertEquals(100L, evenement.fermetureId());
        assertEquals(2L, evenement.lieuId());
        assertEquals("Musée du Bardo", evenement.nomLieu());
        assertEquals(debut, evenement.dateDebut());
        assertEquals(fin, evenement.dateFin());

        assertEquals(
                "Travaux de maintenance",
                evenement.motif()
        );

        assertNotNull(evenement.datePublication());

        verifyNoMoreInteractions(outboxService);
    }

    // TEST 3 - Date de début manquante

    @Test
    void doitRefuserDateDebutManquante() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        null, fin, "Maintenance"
                )
        );
    }

    // TEST 4 - Date de fin manquante

    @Test
    void doitRefuserDateFinManquante() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut, null, "Maintenance"
                )
        );
    }

    // TEST 5 - Dates identiques

    @Test
    void doitRefuserDatesIdentiques() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut, debut, "Maintenance"
                )
        );
    }

    // TEST 6 - Date de fin antérieure

    @Test
    void doitRefuserDateFinAnterieure() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut,
                        debut.minusHours(1),
                        "Maintenance"
                )
        );
    }

    // TEST 7 - Lieu inexistant

    @Test
    void doitRefuserLieuInexistant() {

        when(entityManager.find(
                Lieu.class,
                999L,
                LockModeType.PESSIMISTIC_WRITE
        )).thenReturn(null);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fermetureService.ajouterFermeture(
                                999L, demande
                        )
                );

        assertEquals(404, exception.getStatusCode().value());

        verifyNoInteractions(
                fermetureLieuRepository,
                outboxService
        );
    }

    // TEST 8 - Chevauchement

    @Test
    void doitRefuserFermetureChevauchante() {

        when(entityManager.find(
                Lieu.class,
                2L,
                LockModeType.PESSIMISTIC_WRITE
        )).thenReturn(lieu);

        when(fermetureLieuRepository.compterFermetures(
                2L, debut, fin
        )).thenReturn(1L);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fermetureService.ajouterFermeture(
                                2L, demande
                        )
                );

        assertEquals(409, exception.getStatusCode().value());

        verify(fermetureLieuRepository, never())
                .save(any(FermetureLieu.class));

        verifyNoInteractions(outboxService);
    }

    // TEST 9 - Consultation des fermetures

    @Test
    void doitAfficherFermetures() {

        when(lieuService.afficherLieuParId(2L))
                .thenReturn(lieu);

        when(fermetureLieuRepository
                .findByLieuIdOrderByDateDebutAsc(2L))
                .thenReturn(List.of(fermeture));

        List<FermetureLieuService.Resultat> resultats =
                fermetureService.afficherFermetures(2L);

        assertEquals(1, resultats.size());

        FermetureLieuService.Resultat resultat =
                resultats.get(0);

        assertEquals(100L, resultat.id());
        assertEquals(2L, resultat.lieuId());
        assertEquals(debut, resultat.dateDebut());
        assertEquals(fin, resultat.dateFin());

        verify(lieuService).afficherLieuParId(2L);

        verifyNoInteractions(outboxService);
    }

    // TEST 10 - Lieu disponible

    @Test
    void doitRetournerLieuDisponible() {

        when(lieuService.afficherLieuParId(2L))
                .thenReturn(lieu);

        when(fermetureLieuRepository.compterFermetures(
                2L, debut, fin
        )).thenReturn(0L);

        FermetureLieuService.Disponibilite resultat =
                fermetureService.verifierDisponibilite(
                        2L, debut, fin
                );

        assertTrue(resultat.disponible());
        assertEquals(2L, resultat.lieuId());
        assertEquals("Musée du Bardo", resultat.nomLieu());
        assertEquals(debut, resultat.debut());
        assertEquals(fin, resultat.fin());

        assertEquals(
                "Aucune fermeture enregistrée pendant cette période.",
                resultat.message()
        );

        verifyNoInteractions(outboxService);
    }

    // TEST 11 - Lieu temporairement fermé

    @Test
    void doitRetournerLieuIndisponible() {

        when(lieuService.afficherLieuParId(2L))
                .thenReturn(lieu);

        when(fermetureLieuRepository.compterFermetures(
                2L, debut, fin
        )).thenReturn(1L);

        FermetureLieuService.Disponibilite resultat =
                fermetureService.verifierDisponibilite(
                        2L, debut, fin
                );

        assertFalse(resultat.disponible());

        assertEquals(
                "Ce lieu est temporairement fermé pendant cette période.",
                resultat.message()
        );

        verifyNoInteractions(outboxService);
    }

    // TEST 12 - Suppression d'une fermeture

    @Test
    void doitSupprimerFermeture() {

        when(lieuService.afficherLieuParId(2L))
                .thenReturn(lieu);

        when(fermetureLieuRepository.findById(100L))
                .thenReturn(Optional.of(fermeture));

        fermetureService.supprimerFermeture(2L, 100L);

        verify(fermetureLieuRepository).delete(fermeture);

        verifyNoInteractions(outboxService);
    }

    // TEST 13 - Fermeture inexistante

    @Test
    void doitRefuserSuppressionFermetureInexistante() {

        when(lieuService.afficherLieuParId(2L))
                .thenReturn(lieu);

        when(fermetureLieuRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fermetureService.supprimerFermeture(
                                2L, 999L
                        )
                );

        assertEquals(404, exception.getStatusCode().value());

        verify(fermetureLieuRepository, never())
                .delete(any(FermetureLieu.class));

        verifyNoInteractions(outboxService);
    }

    // TEST 14 - Fermeture appartenant à un autre lieu

    @Test
    void doitRefuserSuppressionFermetureAutreLieu() {

        Lieu autreLieu = new Lieu();
        autreLieu.setId(5L);
        autreLieu.setNom("Site de Carthage");

        when(lieuService.afficherLieuParId(5L))
                .thenReturn(autreLieu);

        when(fermetureLieuRepository.findById(100L))
                .thenReturn(Optional.of(fermeture));

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fermetureService.supprimerFermeture(
                                5L, 100L
                        )
                );

        assertEquals(404, exception.getStatusCode().value());

        verify(fermetureLieuRepository, never())
                .delete(any(FermetureLieu.class));

        verifyNoInteractions(outboxService);
    }

    // ==========================================
    // NOUVEAUX TESTS
    // ==========================================

    // TEST 15 - Demande nulle

    @Test
    void doitRefuserDemandeNulle() {

        verifierDemandeInvalide(null);
    }

    // TEST 16 - Motif nul

    @Test
    void doitRefuserMotifNull() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut, fin, null
                )
        );
    }

    // TEST 17 - Motif vide

    @Test
    void doitRefuserMotifVide() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut, fin, "   "
                )
        );
    }

    // TEST 18 - Motif trop long

    @Test
    void doitRefuserMotifTropLong() {

        verifierDemandeInvalide(
                new FermetureLieuService.Demande(
                        debut, fin, "A".repeat(501)
                )
        );
    }

    // TEST 19 - Échec de sauvegarde de la fermeture

    @Test
    void neDoitPasEnregistrerEvenementSiSauvegardeEchoue() {

        when(entityManager.find(
                Lieu.class,
                2L,
                LockModeType.PESSIMISTIC_WRITE
        )).thenReturn(lieu);

        when(fermetureLieuRepository.save(
                any(FermetureLieu.class)
        )).thenThrow(
                new IllegalStateException("Erreur PostgreSQL")
        );

        assertThrows(
                IllegalStateException.class,
                () -> fermetureService.ajouterFermeture(
                        2L, demande
                )
        );

        verifyNoInteractions(outboxService);
    }

    // TEST 20 - Échec d'enregistrement Outbox

    @Test
    void doitPropagerErreurOutbox() {

        preparerCreationValide();

        doThrow(
                new IllegalStateException("Erreur Outbox")
        ).when(outboxService).enregistrerEvenement(
                anyString(),
                eq("LIEU_FERME_TEMPORAIREMENT"),
                eq(RabbitMQConfig.LIEU_FERME_QUEUE),
                any(LieuFermeEvent.class)
        );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> fermetureService.ajouterFermeture(
                                2L, demande
                        )
                );

        assertEquals("Erreur Outbox", exception.getMessage());

        verify(fermetureLieuRepository)
                .save(any(FermetureLieu.class));

        verify(outboxService).enregistrerEvenement(
                anyString(),
                eq("LIEU_FERME_TEMPORAIREMENT"),
                eq(RabbitMQConfig.LIEU_FERME_QUEUE),
                any(LieuFermeEvent.class)
        );
    }

    // ==========================================
    // Méthodes utilitaires
    // ==========================================

    private void preparerCreationValide() {

        when(entityManager.find(
                Lieu.class,
                2L,
                LockModeType.PESSIMISTIC_WRITE
        )).thenReturn(lieu);

        when(fermetureLieuRepository.save(
                any(FermetureLieu.class)
        )).thenAnswer(invocation -> {

            FermetureLieu nouvelleFermeture =
                    invocation.getArgument(0);

            nouvelleFermeture.setId(100L);

            return nouvelleFermeture;
        });
    }

    private void verifierDemandeInvalide(
            FermetureLieuService.Demande demandeInvalide
    ) {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fermetureService.ajouterFermeture(
                                2L, demandeInvalide
                        )
                );

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(
                entityManager,
                fermetureLieuRepository,
                outboxService
        );
    }
}