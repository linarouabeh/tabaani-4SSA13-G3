
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.repositories.TagRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock
    private TagRepository tagRepository;

    @Mock
    private LieuRepository lieuRepository;

    @InjectMocks
    private TagService tagService;

    private Tag tag;

    @BeforeEach
    void setUp() {

        tag = new Tag();
        tag.setId(1L);
        tag.setNom("Culture");
    }

    // ==========================================
    // CREATE
    // ==========================================

    @Test
    void doitAjouterUnTag() {

        when(tagRepository.saveAndFlush(any(Tag.class)))
                .thenAnswer(invocation -> {
                    Tag nouveau = invocation.getArgument(0);
                    nouveau.setId(2L);
                    return nouveau;
                });

        Tag resultat = tagService.ajouterTag(tag);

        assertEquals(2L, resultat.getId());
        assertEquals("Culture", resultat.getNom());

        verify(tagRepository).existsByNom("Culture");
        verify(tagRepository).saveAndFlush(any(Tag.class));
    }

    @Test
    void doitNettoyerLeNomEtIgnorerIdClient() {

        tag.setNom("  Culture  ");
        tag.setId(999L);

        when(tagRepository.saveAndFlush(any(Tag.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        Tag resultat = tagService.ajouterTag(tag);

        assertEquals("Culture", resultat.getNom());
        assertNull(resultat.getId());

        verify(tagRepository).existsByNom("Culture");
    }

    @Test
    void doitRefuserUnNomVide() {

        tag.setNom("");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.ajouterTag(tag)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(tagRepository);
    }

    @Test
    void doitRefuserUnNomNull() {

        tag.setNom(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.ajouterTag(tag)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(tagRepository);
    }

    @Test
    void doitRefuserUnNomAvecEspacesUniquement() {

        tag.setNom("   ");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.ajouterTag(tag)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(tagRepository);
    }

    @Test
    void doitRefuserUnTagEnDouble() {

        when(tagRepository.existsByNom("Culture"))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.ajouterTag(tag)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(tagRepository, never()).saveAndFlush(any());
    }

    @Test
    void doitGererUneViolationUniciteSQL() {

        when(tagRepository.saveAndFlush(any(Tag.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Violation de contrainte unique"
                ));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.ajouterTag(tag)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // READ
    // ==========================================

    @Test
    void doitAfficherTousLesTags() {

        when(tagRepository.findAll())
                .thenReturn(List.of(tag));

        List<Tag> resultat = tagService.afficherTags();

        assertEquals(1, resultat.size());
        assertEquals("Culture", resultat.get(0).getNom());

        verify(tagRepository).findAll();
    }

    @Test
    void doitRetournerUneListeVide() {

        when(tagRepository.findAll())
                .thenReturn(List.of());

        List<Tag> resultat = tagService.afficherTags();

        assertNotNull(resultat);
        assertTrue(resultat.isEmpty());
    }

    @Test
    void doitAfficherUnTagParId() {

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        Tag resultat = tagService.afficherTag(1L);

        assertEquals(1L, resultat.getId());
        assertEquals("Culture", resultat.getNom());
    }

    @Test
    void doitRetourner404PourTagInexistant() {

        when(tagRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.afficherTag(999L)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // UPDATE
    // ==========================================

    @Test
    void doitModifierUnTag() {

        Tag demande = new Tag();
        demande.setId(999L);
        demande.setNom("  Nature  ");

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(tagRepository.saveAndFlush(tag))
                .thenReturn(tag);

        Tag resultat = tagService.modifierTag(1L, demande);

        assertEquals(1L, resultat.getId());
        assertEquals("Nature", resultat.getNom());

        verify(tagRepository)
                .existsByNomAndIdNot("Nature", 1L);

        verify(tagRepository).saveAndFlush(tag);
    }

    @Test
    void doitAutoriserLaConservationDuMemeNom() {

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(tagRepository.saveAndFlush(tag))
                .thenReturn(tag);

        Tag resultat = tagService.modifierTag(1L, tag);

        assertEquals("Culture", resultat.getNom());

        verify(tagRepository)
                .existsByNomAndIdNot("Culture", 1L);
    }

    @Test
    void doitRefuserModificationVersNomExistant() {

        Tag demande = new Tag();
        demande.setNom("Nature");

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(tagRepository.existsByNomAndIdNot("Nature", 1L))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.modifierTag(1L, demande)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals("Culture", tag.getNom());

        verify(tagRepository, never()).saveAndFlush(any());
    }

    // ==========================================
    // DELETE
    // ==========================================

    @Test
    void doitSupprimerUnTagSansDependances() {

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        assertDoesNotThrow(
                () -> tagService.supprimerTag(1L)
        );

        var ordre = inOrder(lieuRepository, tagRepository);

        ordre.verify(lieuRepository).existsByTags_Id(1L);
        ordre.verify(tagRepository).delete(tag);
        ordre.verify(tagRepository).flush();
    }

    @Test
    void doitRefuserSuppressionTagAssocie() {

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(lieuRepository.existsByTags_Id(1L))
                .thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.supprimerTag(1L)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(tagRepository, never()).delete(any());
        verify(tagRepository, never()).flush();
    }

    @Test
    void doitGererViolationContrainteSuppression() {

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        doThrow(new DataIntegrityViolationException(
                "Violation de clé étrangère"
        )).when(tagRepository).flush();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tagService.supprimerTag(1L)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(tagRepository).delete(tag);
        verify(tagRepository).flush();
    }
}
