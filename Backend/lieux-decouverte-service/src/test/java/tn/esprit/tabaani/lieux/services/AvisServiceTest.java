package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.entities.Avis;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.repositories.AvisRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AvisServiceTest {

    @Mock
    private AvisRepository avisRepository;

    @Mock
    private LieuRepository lieuRepository;

    @InjectMocks
    private AvisService avisService;

    private Lieu lieu;
    private Avis avis;
    private LocalDateTime dateCreation;

    @BeforeEach
    void setUp() {

        lieu = new Lieu();
        lieu.setId(2L);
        lieu.setNom("Musée du Bardo");

        dateCreation = LocalDateTime.of(
                2026, 12, 24, 10, 0
        );

        avis = new Avis();
        avis.setId(1L);
        avis.setLieu(lieu);
        avis.setNote(5);
        avis.setCommentaire("Très beau musée");
        avis.setAuteurId("user-001");
        avis.setDateCreation(dateCreation);
    }

    // ==========================================
    // CREATE
    // ==========================================

    @Test
    void doitAjouterAvis() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(avisRepository.saveAndFlush(any(Avis.class)))
                .thenAnswer(invocation -> {
                    Avis nouveau = invocation.getArgument(0);
                    nouveau.setId(10L);
                    return nouveau;
                });

        var resultat = avisService.ajouterAvis(
                2L, 5, "Excellent musée", "user-001"
        );

        assertEquals(10L, resultat.id());
        assertEquals(5, resultat.note());
        assertEquals("Excellent musée", resultat.commentaire());
        assertEquals("user-001", resultat.auteurId());
        assertNotNull(resultat.dateCreation());

        verify(avisRepository).saveAndFlush(any(Avis.class));
    }

    @Test
    void doitNettoyerEspacesCreation() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(avisRepository.saveAndFlush(any(Avis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var resultat = avisService.ajouterAvis(
                2L, 4, "  Beau musée  ", "  user-001  "
        );

        assertEquals("Beau musée", resultat.commentaire());
        assertEquals("user-001", resultat.auteurId());
    }

    @Test
    void doitRefuserCreationLieuInexistant() {

        when(lieuRepository.findById(999999L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        999999L, 5, "Excellent", "user-001"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(avisRepository);
    }

    // ==========================================
    // VALIDATION NOTE
    // ==========================================

    @Test
    void doitRefuserNoteNulle() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, null, "Excellent", "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(lieuRepository, avisRepository);
    }

    @Test
    void doitRefuserNoteInferieureAUn() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 0, "Excellent", "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserNoteSuperieureACinq() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 6, "Excellent", "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitAccepterNoteMinimale() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(avisRepository.saveAndFlush(any(Avis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var resultat = avisService.ajouterAvis(
                2L, 1, "Décevant", "user-001"
        );

        assertEquals(1, resultat.note());
    }

    // ==========================================
    // VALIDATION COMMENTAIRE
    // ==========================================

    @Test
    void doitRefuserCommentaireNull() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, null, "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserCommentaireVide() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "   ", "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserCommentaireTropLong() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "a".repeat(256), "user-001"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // ==========================================
    // VALIDATION AUTEUR
    // ==========================================

    @Test
    void doitRefuserAuteurNull() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "Excellent", null
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserAuteurVide() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "Excellent", "   "
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserAuteurTropLong() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "Excellent", "a".repeat(256)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // ==========================================
    // READ ALL
    // ==========================================

    @Test
    void doitAfficherAvisDuLieu() {

        when(lieuRepository.existsById(2L))
                .thenReturn(true);

        when(avisRepository.findByLieu_IdOrderByIdAsc(2L))
                .thenReturn(List.of(avis));

        var resultat = avisService.afficherAvisDuLieu(2L);

        assertEquals(1, resultat.size());
        assertEquals(1L, resultat.get(0).id());
        assertEquals(5, resultat.get(0).note());
    }

    @Test
    void doitRetournerListeVide() {

        when(lieuRepository.existsById(2L))
                .thenReturn(true);

        when(avisRepository.findByLieu_IdOrderByIdAsc(2L))
                .thenReturn(List.of());

        assertTrue(
                avisService.afficherAvisDuLieu(2L).isEmpty()
        );
    }

    @Test
    void doitRefuserListeLieuInexistant() {

        when(lieuRepository.existsById(999999L))
                .thenReturn(false);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.afficherAvisDuLieu(999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(avisRepository);
    }

    // ==========================================
    // READ BY ID
    // ==========================================

    @Test
    void doitAfficherAvisParId() {

        when(avisRepository.findByIdAndLieu_Id(1L, 2L))
                .thenReturn(Optional.of(avis));

        var resultat = avisService.afficherAvis(2L, 1L);

        assertEquals(1L, resultat.id());
        assertEquals("Très beau musée", resultat.commentaire());
        assertEquals("user-001", resultat.auteurId());
        assertEquals(dateCreation, resultat.dateCreation());
    }

    @Test
    void doitRefuserAvisInexistant() {

        when(avisRepository.findByIdAndLieu_Id(999999L, 2L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.afficherAvis(2L, 999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());
    }

    @Test
    void doitRefuserAvisAutreLieu() {

        when(avisRepository.findByIdAndLieu_Id(1L, 5L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.afficherAvis(5L, 1L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());
    }

    // ==========================================
    // UPDATE
    // ==========================================

    @Test
    void doitModifierAvisSansChangerAuteurEtDate() {

        when(avisRepository.findByIdAndLieu_Id(1L, 2L))
                .thenReturn(Optional.of(avis));

        when(avisRepository.saveAndFlush(avis))
                .thenReturn(avis);

        var resultat = avisService.modifierAvis(
                2L, 1L, 4, "  Nouvelle appréciation  "
        );

        assertEquals(1L, resultat.id());
        assertEquals(4, resultat.note());
        assertEquals("Nouvelle appréciation",
                resultat.commentaire());

        assertEquals("user-001", resultat.auteurId());
        assertEquals(dateCreation, resultat.dateCreation());
        assertEquals(2L, avis.getLieu().getId());

        verify(avisRepository).saveAndFlush(avis);
    }

    @Test
    void doitRefuserModificationNoteInvalide() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.modifierAvis(
                        2L, 1L, 10, "Modification"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(avisRepository);
    }

    @Test
    void doitRefuserModificationAvisAutreLieu() {

        when(avisRepository.findByIdAndLieu_Id(1L, 5L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.modifierAvis(
                        5L, 1L, 4, "Modification"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(avisRepository, never())
                .saveAndFlush(any(Avis.class));
    }

    // ==========================================
    // DELETE
    // ==========================================

    @Test
    void doitSupprimerAvis() {

        when(avisRepository.findByIdAndLieu_Id(1L, 2L))
                .thenReturn(Optional.of(avis));

        assertDoesNotThrow(
                () -> avisService.supprimerAvis(2L, 1L)
        );

        verify(avisRepository).delete(avis);
        verify(avisRepository).flush();
    }

    @Test
    void doitRefuserSuppressionAvisInexistant() {

        when(avisRepository.findByIdAndLieu_Id(999999L, 2L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.supprimerAvis(2L, 999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(avisRepository, never())
                .delete(any(Avis.class));
    }

    // ==========================================
    // CONFLIT BASE DE DONNEES
    // ==========================================

    @Test
    void doitGererConflitEnregistrement() {

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(avisRepository.saveAndFlush(any(Avis.class)))
                .thenThrow(
                        new DataIntegrityViolationException(
                                "Conflit SQL"
                        )
                );

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> avisService.ajouterAvis(
                        2L, 5, "Excellent", "user-001"
                )
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());
    }
}