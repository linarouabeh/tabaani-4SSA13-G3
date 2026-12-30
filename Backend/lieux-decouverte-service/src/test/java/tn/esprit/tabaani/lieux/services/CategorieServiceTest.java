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

import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.repositories.CategorieRepository;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategorieServiceTest {

    @Mock
    private CategorieRepository categorieRepository;

    @Mock
    private LieuRepository lieuRepository;

    @InjectMocks
    private CategorieService categorieService;

    private Categorie categorie;

    @BeforeEach
    void setUp() {

        categorie = new Categorie();
        categorie.setId(1L);
        categorie.setNom("Culture");
        categorie.setDescription("Sites culturels");
    }

    // TEST 1 - Création
    @Test
    void ajouterCategorieAvecSucces() {

        when(categorieRepository.save(categorie))
                .thenReturn(categorie);

        Categorie resultat =
                categorieService.ajouterCategorie(categorie);

        assertNotNull(resultat);
        assertEquals("Culture", resultat.getNom());

        verify(categorieRepository).save(categorie);
    }

    // TEST 2 - Ignorer un ID fourni par le client
    @Test
    void ajouterCategorieReinitialiseId() {

        categorie.setId(999L);

        when(categorieRepository.save(categorie))
                .thenAnswer(invocation -> {
                    Categorie c = invocation.getArgument(0);

                    assertNull(c.getId());

                    c.setId(10L);
                    return c;
                });

        Categorie resultat =
                categorieService.ajouterCategorie(categorie);

        assertEquals(10L, resultat.getId());
    }

    // TEST 3 - Consultation de toutes les catégories
    @Test
    void afficherToutesLesCategories() {

        when(categorieRepository.findAll())
                .thenReturn(List.of(categorie));

        List<Categorie> resultat =
                categorieService.afficherCategories();

        assertEquals(1, resultat.size());
        assertEquals("Culture", resultat.get(0).getNom());

        verify(categorieRepository).findAll();
    }

    // TEST 4 - Liste vide
    @Test
    void afficherCategoriesListeVide() {

        when(categorieRepository.findAll())
                .thenReturn(List.of());

        List<Categorie> resultat =
                categorieService.afficherCategories();

        assertNotNull(resultat);
        assertTrue(resultat.isEmpty());
    }

    // TEST 5 - Consultation par ID
    @Test
    void afficherCategorieExistante() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        Categorie resultat =
                categorieService.afficherCategorie(1L);

        assertEquals(1L, resultat.getId());
        assertEquals("Culture", resultat.getNom());
    }

    // TEST 6 - Catégorie inexistante
    @Test
    void afficherCategorieInexistante() {

        when(categorieRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> categorieService.afficherCategorie(999L)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );
    }

    // TEST 7 - Modification
    @Test
    void modifierCategorieAvecSucces() {

        Categorie demande = new Categorie();
        demande.setId(999L);
        demande.setNom("Nature");
        demande.setDescription("Parcs naturels");

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(categorieRepository.save(categorie))
                .thenReturn(categorie);

        Categorie resultat =
                categorieService.modifierCategorie(1L, demande);

        assertEquals(1L, resultat.getId());
        assertEquals("Nature", resultat.getNom());
        assertEquals("Parcs naturels", resultat.getDescription());

        verify(categorieRepository).save(categorie);
    }

    // TEST 8 - Modification inexistante
    @Test
    void modifierCategorieInexistante() {

        when(categorieRepository.findById(999L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> categorieService.modifierCategorie(
                                999L, categorie
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(categorieRepository, never()).save(any());
    }

    // TEST 9 - Suppression autorisée
    @Test
    void supprimerCategorieSansDependances() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(lieuRepository.existsByCategorie_Id(1L))
                .thenReturn(false);

        assertDoesNotThrow(
                () -> categorieService.supprimerCategorie(1L)
        );

        verify(categorieRepository).delete(categorie);
        verify(categorieRepository).flush();
    }

    // TEST 10 - Suppression protégée
    @Test
    void supprimerCategorieUtiliseeParLieu() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(lieuRepository.existsByCategorie_Id(1L))
                .thenReturn(true);

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> categorieService.supprimerCategorie(1L)
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(categorieRepository, never()).delete(any());
        verify(categorieRepository, never()).flush();
    }

    // TEST 11 - Violation de contrainte SQL
    @Test
    void supprimerCategorieAvecViolationContrainte() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(lieuRepository.existsByCategorie_Id(1L))
                .thenReturn(false);

        doThrow(new DataIntegrityViolationException(
                "Violation de clé étrangère"
        )).when(categorieRepository).flush();

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> categorieService.supprimerCategorie(1L)
                );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(categorieRepository).delete(categorie);
        verify(categorieRepository).flush();
    }
}