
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

import tn.esprit.tabaani.lieux.entities.Lieu;
import tn.esprit.tabaani.lieux.entities.Photo;
import tn.esprit.tabaani.lieux.repositories.LieuRepository;
import tn.esprit.tabaani.lieux.repositories.PhotoRepository;
import tn.esprit.tabaani.lieux.repositories.DossierModerationRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PhotoServiceTest {

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private LieuRepository lieuRepository;

    @Mock
    private DossierModerationRepository dossierRepository;

    @InjectMocks
    private PhotoService photoService;

    private Lieu lieu;
    private Photo photo;

    private static final String URL =
            "https://example.com/photo.jpg";

    private static final String NOUVELLE_URL =
            "https://example.com/photo-modifiee.jpg";

    @BeforeEach
    void setUp() {
        lieu = new Lieu();
        lieu.setId(2L);
        lieu.setNom("Musee du Bardo");

        photo = new Photo();
        photo.setId(8L);
        photo.setLieu(lieu);
        photo.setUrl(URL);
        photo.setLegende("Photo originale");
    }

    // ==========================================
    // CREATE
    // ==========================================

    // Test 1
    @Test
    void doitAjouterPhoto() {
        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.saveAndFlush(any(Photo.class)))
                .thenAnswer(invocation -> {
                    Photo p = invocation.getArgument(0);
                    p.setId(8L);
                    return p;
                });

        var resultat = photoService.ajouterPhoto(
                2L, URL, "Nouvelle photo"
        );

        assertEquals(8L, resultat.id());
        assertEquals(URL, resultat.url());
        assertEquals("Nouvelle photo", resultat.legende());

        verify(photoRepository).saveAndFlush(any(Photo.class));
    }

    // Test 2
    @Test
    void doitRefuserCreationPourLieuInexistant() {
        when(lieuRepository.findById(999999L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        999999L, URL, "Test"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(photoRepository);
    }

    // Test 3
    @Test
    void doitAccepterLegendeNulle() {
        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.saveAndFlush(any(Photo.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        var resultat = photoService.ajouterPhoto(
                2L, URL, null
        );

        assertNull(resultat.legende());
        assertEquals(URL, resultat.url());
    }

    // Test 4
    @Test
    void doitNormaliserUrl() {
        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.saveAndFlush(any(Photo.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        var resultat = photoService.ajouterPhoto(
                2L, "  " + URL + "  ", "Test"
        );

        assertEquals(URL, resultat.url());
    }

    // Test 5
    @Test
    void doitGererConflitEnregistrement() {
        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.saveAndFlush(any(Photo.class)))
                .thenThrow(new DataIntegrityViolationException(
                        "Conflit SQL"
                ));

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, URL, "Test"
                )
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    // Test 6
    @Test
    void doitRefuserUrlNulle() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, null, "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(lieuRepository, photoRepository);
    }

    // Test 7
    @Test
    void doitRefuserUrlVide() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, "", "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(lieuRepository, photoRepository);
    }

    // Test 8
    @Test
    void doitRefuserUrlComposeeEspaces() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, "   ", "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // Test 9
    @Test
    void doitRefuserUrlTropLongue() {
        String urlLongue =
                "https://example.com/" + "a".repeat(256);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, urlLongue, "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // Test 10
    @Test
    void doitRefuserUrlInvalide() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, "url-invalide", "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(lieuRepository, photoRepository);
    }

    // Test 11
    @Test
    void doitRefuserProtocoleFtp() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L,
                        "ftp://example.com/photo.jpg",
                        "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // Test 12
    @Test
    void doitRefuserUrlSansHote() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, "https:///photo.jpg", "Test"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());
    }

    // Test 13
    @Test
    void doitAccepterProtocoleHttp() {
        String urlHttp = "http://example.com/photo.jpg";

        when(lieuRepository.findById(2L))
                .thenReturn(Optional.of(lieu));

        when(photoRepository.saveAndFlush(any(Photo.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        var resultat = photoService.ajouterPhoto(
                2L, urlHttp, "Test HTTP"
        );

        assertEquals(urlHttp, resultat.url());
    }

    // Test 14
    @Test
    void doitRefuserLegendeTropLongue() {
        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.ajouterPhoto(
                        2L, URL, "a".repeat(256)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verifyNoInteractions(lieuRepository, photoRepository);
    }

    // ==========================================
    // READ
    // ==========================================

    // Test 15
    @Test
    void doitAfficherPhotos() {
        when(lieuRepository.existsById(2L))
                .thenReturn(true);

        when(photoRepository.findByLieu_IdOrderByIdAsc(2L))
                .thenReturn(List.of(photo));

        var resultat = photoService.afficherPhotos(2L);

        assertEquals(1, resultat.size());
        assertEquals(8L, resultat.get(0).id());
        assertEquals(URL, resultat.get(0).url());
    }

    // Test 16
    @Test
    void doitRetournerListeVide() {
        when(lieuRepository.existsById(2L))
                .thenReturn(true);

        when(photoRepository.findByLieu_IdOrderByIdAsc(2L))
                .thenReturn(List.of());

        assertTrue(photoService.afficherPhotos(2L).isEmpty());
    }

    // Test 17
    @Test
    void doitRefuserConsultationLieuInexistant() {
        when(lieuRepository.existsById(999999L))
                .thenReturn(false);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.afficherPhotos(999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verifyNoInteractions(photoRepository);
    }

    // Test 18
    @Test
    void doitAfficherPhotoParId() {
        when(photoRepository.findByIdAndLieu_Id(8L, 2L))
                .thenReturn(Optional.of(photo));

        var resultat = photoService.afficherPhoto(2L, 8L);

        assertEquals(8L, resultat.id());
        assertEquals(URL, resultat.url());
        assertEquals("Photo originale", resultat.legende());
    }

    // Test 19
    @Test
    void doitRefuserPhotoInexistante() {
        when(photoRepository.findByIdAndLieu_Id(999999L, 2L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.afficherPhoto(2L, 999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());
    }

    // ==========================================
    // UPDATE
    // ==========================================

    // Test 20
    @Test
    void doitModifierPhotoLibre() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.existsByPhoto_Id(8L))
                .thenReturn(false);

        when(photoRepository.saveAndFlush(photo))
                .thenReturn(photo);

        var resultat = photoService.modifierPhoto(
                2L, 8L, NOUVELLE_URL, "Photo modifiee"
        );

        assertEquals(NOUVELLE_URL, resultat.url());
        assertEquals("Photo modifiee", resultat.legende());
        assertEquals(8L, resultat.id());

        verify(photoRepository).saveAndFlush(photo);
    }

    // Test 21
    @Test
    void doitRefuserModificationUrlPhotoSignalee() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.existsByPhoto_Id(8L))
                .thenReturn(true);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.modifierPhoto(
                        2L, 8L, NOUVELLE_URL, "Test"
                )
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals(URL, photo.getUrl());

        verify(photoRepository, never())
                .saveAndFlush(any(Photo.class));
    }

    // Test 22
    @Test
    void doitAutoriserModificationLegendePhotoSignalee() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(photoRepository.saveAndFlush(photo))
                .thenReturn(photo);

        var resultat = photoService.modifierPhoto(
                2L, 8L, URL, "Nouvelle legende"
        );

        assertEquals(URL, resultat.url());
        assertEquals("Nouvelle legende", resultat.legende());

        verifyNoInteractions(dossierRepository);
        verify(photoRepository).saveAndFlush(photo);
    }

    // Test 23
    @Test
    void doitRefuserModificationPhotoAutreLieu() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.modifierPhoto(
                        5L, 8L, NOUVELLE_URL, "Test"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        assertEquals(URL, photo.getUrl());

        verify(photoRepository, never())
                .saveAndFlush(any(Photo.class));
    }

    // ==========================================
    // DELETE
    // ==========================================

    // Test 24
    @Test
    void doitSupprimerPhotoLibre() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.existsByPhoto_Id(8L))
                .thenReturn(false);

        assertDoesNotThrow(
                () -> photoService.supprimerPhoto(2L, 8L)
        );

        verify(photoRepository).delete(photo);
        verify(photoRepository).flush();
    }

    // Test 25
    @Test
    void doitRefuserSuppressionPhotoSignalee() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.existsByPhoto_Id(8L))
                .thenReturn(true);

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.supprimerPhoto(2L, 8L)
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        verify(photoRepository, never())
                .delete(any(Photo.class));

        verify(photoRepository, never()).flush();
    }

    // Test 26
    @Test
    void doitRefuserSuppressionPhotoInexistante() {
        when(photoRepository.findByIdForUpdate(999999L))
                .thenReturn(Optional.empty());

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.supprimerPhoto(2L, 999999L)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());

        verify(photoRepository, never())
                .delete(any(Photo.class));
    }

    // Test 27
    @Test
    void doitGererConflitSuppression() {
        when(photoRepository.findByIdForUpdate(8L))
                .thenReturn(Optional.of(photo));

        when(dossierRepository.existsByPhoto_Id(8L))
                .thenReturn(false);

        doThrow(new DataIntegrityViolationException(
                "Contrainte SQL"
        )).when(photoRepository).flush();

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> photoService.supprimerPhoto(2L, 8L)
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        verify(photoRepository).delete(photo);
        verify(photoRepository).flush();
    }
}
