
package tn.esprit.tabaani.lieux.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.dto.LieuSupprimeEvent;
import tn.esprit.tabaani.lieux.entities.Categorie;
import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.Tag;
import tn.esprit.tabaani.lieux.repositories.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LieuServiceTest {

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private CategorieRepository categorieRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private AvisRepository avisRepository;

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private FermetureLieuRepository fermetureLieuRepository;

    @Mock
    private VisitePlanifieeRepository visitePlanifieeRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private LieuService lieuService;

    private Lieu lieu;
    private Categorie categorie;
    private Tag tag;

    @BeforeEach
    void setUp() {

        categorie = new Categorie();
        categorie.setId(1L);

        tag = new Tag();
        tag.setId(1L);

        lieu = new Lieu();
        lieu.setId(1L);
        lieu.setNom("Musée du Bardo");
        lieu.setDescription("Lieu touristique");
        lieu.setAdresse("Tunis");
        lieu.setLatitude(36.809);
        lieu.setLongitude(10.134);
        lieu.setCategorie(categorie);
        lieu.setTags(Set.of(tag));
    }

    // ==========================================
    // CREATE
    // ==========================================

    @Test
    void doitAjouterUnLieu() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(lieuRepository.save(lieu))
                .thenReturn(lieu);

        Lieu resultat = lieuService.ajouterLieu(lieu);

        assertNotNull(resultat);
        assertEquals("Musée du Bardo", resultat.getNom());
        assertEquals(categorie, resultat.getCategorie());
        assertTrue(resultat.getTags().contains(tag));

        verify(lieuRepository).save(lieu);
    }

    @Test
    void doitRefuserUnLieuSansCategorie() {

        lieu.setCategorie(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.ajouterLieu(lieu)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    @Test
    void doitRefuserUneCategorieSansId() {

        categorie.setId(null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.ajouterLieu(lieu)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    @Test
    void doitRefuserUneCategorieInexistante() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.ajouterLieu(lieu)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    @Test
    void doitRefuserUnTagInexistant() {

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(tagRepository.findById(1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.ajouterLieu(lieu)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    @Test
    void doitRefuserUnTagSansId() {

        tag.setId(null);

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.ajouterLieu(lieu)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    @Test
    void doitAjouterUnLieuSansTags() {

        lieu.setTags(null);

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(lieuRepository.save(lieu))
                .thenReturn(lieu);

        Lieu resultat = lieuService.ajouterLieu(lieu);

        assertNotNull(resultat.getTags());
        assertTrue(resultat.getTags().isEmpty());

        verifyNoInteractions(tagRepository);
        verify(lieuRepository).save(lieu);
    }

    // ==========================================
    // READ
    // ==========================================

    @Test
    void doitAfficherTousLesLieux() {

        when(lieuRepository.findAll())
                .thenReturn(List.of(lieu));

        List<Lieu> resultat = lieuService.afficherLieux();

        assertEquals(1, resultat.size());
        assertEquals("Musée du Bardo", resultat.get(0).getNom());

        verify(lieuRepository).findAll();
    }

    @Test
    void doitAfficherUnLieuParId() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        Lieu resultat = lieuService.afficherLieuParId(1L);

        assertEquals(1L, resultat.getId());
        assertEquals("Musée du Bardo", resultat.getNom());
    }

    @Test
    void doitRetourner404PourLieuInexistant() {

        when(lieuRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.afficherLieuParId(99L)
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
    void doitModifierUnLieu() {

        Lieu modification = new Lieu();

        modification.setNom("Musée du Bardo rénové");
        modification.setDescription("Nouvelle description");
        modification.setAdresse("Le Bardo");
        modification.setLatitude(36.810);
        modification.setLongitude(10.135);
        modification.setCategorie(categorie);
        modification.setTags(Set.of(tag));

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        when(categorieRepository.findById(1L))
                .thenReturn(Optional.of(categorie));

        when(tagRepository.findById(1L))
                .thenReturn(Optional.of(tag));

        when(lieuRepository.save(lieu))
                .thenReturn(lieu);

        Lieu resultat = lieuService.modifierLieu(
                1L,
                modification
        );

        assertEquals(1L, resultat.getId());
        assertEquals("Musée du Bardo rénové", resultat.getNom());
        assertEquals("Nouvelle description", resultat.getDescription());
        assertEquals("Le Bardo", resultat.getAdresse());
        assertEquals(36.810, resultat.getLatitude());
        assertEquals(10.135, resultat.getLongitude());
        assertEquals(categorie, resultat.getCategorie());
        assertTrue(resultat.getTags().contains(tag));

        verify(lieuRepository).save(lieu);
    }

    @Test
    void doitRefuserLaModificationDUnLieuInexistant() {

        when(lieuRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.modifierLieu(99L, lieu)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).save(any());
    }

    // ==========================================
    // DELETE
    // ==========================================

    @Test
    void doitSupprimerUnLieuSansDependances() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        lieuService.supprimerLieu(1L);

        ArgumentCaptor<LieuSupprimeEvent> captor =
                ArgumentCaptor.forClass(LieuSupprimeEvent.class);

        var ordre = inOrder(lieuRepository, eventPublisher);

        ordre.verify(lieuRepository).delete(lieu);
        ordre.verify(lieuRepository).flush();
        ordre.verify(eventPublisher).publishEvent(captor.capture());

        LieuSupprimeEvent evenement = captor.getValue();

        assertNotNull(evenement);
        assertNotNull(evenement.eventId());
        assertEquals("LIEU_SUPPRIME", evenement.typeEvenement());
        assertEquals(1L, evenement.lieuId());
        assertEquals("Musée du Bardo", evenement.nomLieu());
    }

    @Test
    void doitRefuserLaSuppressionDUnLieuInexistant() {

        when(lieuRepository.findById(99L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.supprimerLieu(99L)
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).delete(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void doitRefuserLaSuppressionAvecAvis() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        when(avisRepository.existsByLieu_Id(1L))
                .thenReturn(true);

        verifierConflitSuppression();
    }

    @Test
    void doitRefuserLaSuppressionAvecPhotos() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.existsByLieu_Id(1L))
                .thenReturn(true);

        verifierConflitSuppression();
    }

    @Test
    void doitRefuserLaSuppressionAvecFermetures() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        when(fermetureLieuRepository.existsByLieu_Id(1L))
                .thenReturn(true);

        verifierConflitSuppression();
    }

    @Test
    void doitRefuserLaSuppressionAvecVisitesPlanifiees() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        when(visitePlanifieeRepository.existsByLieu_Id(1L))
                .thenReturn(true);

        verifierConflitSuppression();
    }

    @Test
    void doitGererUneViolationDeContrainteSQL() {

        when(lieuRepository.findById(1L))
                .thenReturn(Optional.of(lieu));

        doThrow(new DataIntegrityViolationException(
                "Violation de clé étrangère"
        )).when(lieuRepository).flush();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.supprimerLieu(1L)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(lieuRepository).delete(lieu);
        verifyNoInteractions(eventPublisher);
    }

    // ==========================================
    // Méthode utilitaire
    // ==========================================

    private void verifierConflitSuppression() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> lieuService.supprimerLieu(1L)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(lieuRepository, never()).delete(any());
        verify(lieuRepository, never()).flush();
        verifyNoInteractions(eventPublisher);
    }
}
