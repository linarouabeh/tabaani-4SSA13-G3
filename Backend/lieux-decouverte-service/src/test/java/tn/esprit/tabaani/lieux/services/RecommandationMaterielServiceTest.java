package tn.esprit.tabaani.lieux.services;

import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.tabaani.lieux.clients.MarketplaceClient;
import tn.esprit.tabaani.lieux.dto.MaterielDisponibleDto;
import tn.esprit.tabaani.lieux.services.RecommandationMaterielService.Demande;
import tn.esprit.tabaani.lieux.services.RecommandationMaterielService.Resultat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommandationMaterielServiceTest {

    @Mock
    private ILieuService lieuService;

    @Mock
    private MarketplaceClient marketplaceClient;

    @InjectMocks
    private RecommandationMaterielService service;

    private LocalDate debut;
    private LocalDate fin;

    @BeforeEach
    void setUp() {
        debut = LocalDate.of(2027, 1, 10);
        fin = LocalDate.of(2027, 1, 12);
    }

    // ==========================================
    // METHODES UTILITAIRES
    // ==========================================

    private Demande demande(int quantite, String budget) {

        return new Demande(
                "tente",
                quantite,
                debut,
                fin,
                new BigDecimal(budget)
        );
    }

    private MaterielDisponibleDto article(
            Long id,
            String prix,
            String caution
    ) {

        return new MaterielDisponibleDto(
                id,
                "Tente " + id,
                new BigDecimal(prix),
                caution == null
                        ? null
                        : new BigDecimal(caution)
        );
    }

    private void simulerOffres(
            List<MaterielDisponibleDto> offres
    ) {

        when(marketplaceClient.rechercherDisponibles(
                "tente", debut, fin
        )).thenReturn(offres);
    }

    private void simulerErreur(
            RuntimeException erreur
    ) {

        when(marketplaceClient.rechercherDisponibles(
                "tente", debut, fin
        )).thenThrow(erreur);
    }

    private void verifierErreur(
            HttpStatus statutAttendu
    ) {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        2L, demande(1, "100")
                )
        );

        assertEquals(
                statutAttendu,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // TEST 1 : Recommandation complete
    // ==========================================

    @Test
    void doitRecommanderQuantiteDemandee() {

        simulerOffres(List.of(
                article(1L, "10", "20"),
                article(2L, "15", "30")
        ));

        Resultat resultat = service.recommander(
                2L, demande(2, "100")
        );

        assertEquals(2L, resultat.lieuId());
        assertEquals(3, resultat.nombreJours());
        assertEquals(2, resultat.quantiteDemandee());
        assertEquals(2, resultat.quantiteProposee());
        assertEquals(0, resultat.quantiteManquante());
        assertEquals(2, resultat.articles().size());

        assertEquals(
                0,
                new BigDecimal("75")
                        .compareTo(resultat.coutLocation())
        );

        assertEquals(
                0,
                new BigDecimal("50")
                        .compareTo(resultat.cautionTotale())
        );

        verify(lieuService).afficherLieuParId(2L);
    }

    // ==========================================
    // TEST 2 : Articles les moins chers
    // ==========================================

    @Test
    void doitSelectionnerArticlesMoinsChers() {

        simulerOffres(List.of(
                article(1L, "30", "10"),
                article(2L, "10", "10"),
                article(3L, "20", "10")
        ));

        Resultat resultat = service.recommander(
                2L, demande(2, "200")
        );

        assertEquals(2, resultat.quantiteProposee());
        assertEquals(2L, resultat.articles().get(0).id());
        assertEquals(3L, resultat.articles().get(1).id());

        assertEquals(
                0,
                new BigDecimal("90")
                        .compareTo(resultat.coutLocation())
        );
    }

    // ==========================================
    // TEST 3 : Budget insuffisant
    // ==========================================

    @Test
    void doitRespecterBudget() {

        simulerOffres(List.of(
                article(1L, "10", "20"),
                article(2L, "15", "30"),
                article(3L, "20", "40")
        ));

        Resultat resultat = service.recommander(
                2L, demande(3, "50")
        );

        assertEquals(1, resultat.quantiteProposee());
        assertEquals(2, resultat.quantiteManquante());

        assertEquals(
                0,
                new BigDecimal("30")
                        .compareTo(resultat.coutLocation())
        );
    }

    // ==========================================
    // TEST 4 : Budget exactement suffisant
    // ==========================================

    @Test
    void doitAccepterBudgetExact() {

        simulerOffres(List.of(
                article(1L, "10", "20"),
                article(2L, "15", "30")
        ));

        Resultat resultat = service.recommander(
                2L, demande(2, "75")
        );

        assertEquals(2, resultat.quantiteProposee());
        assertEquals(0, resultat.quantiteManquante());

        assertEquals(
                0,
                new BigDecimal("75")
                        .compareTo(resultat.coutLocation())
        );
    }

    // ==========================================
    // TEST 5 : Aucun article disponible
    // ==========================================

    @Test
    void doitGererAbsenceOffres() {

        simulerOffres(List.of());

        Resultat resultat = service.recommander(
                2L, demande(4, "100")
        );

        assertEquals(0, resultat.quantiteProposee());
        assertEquals(4, resultat.quantiteManquante());
        assertEquals(BigDecimal.ZERO, resultat.coutLocation());
        assertEquals(BigDecimal.ZERO, resultat.cautionTotale());
        assertTrue(resultat.articles().isEmpty());
    }

    // ==========================================
    // TEST 6 : Quantite manquante
    // ==========================================

    @Test
    void doitCalculerQuantiteManquante() {

        simulerOffres(List.of(
                article(1L, "10", "20"),
                article(2L, "15", "30")
        ));

        Resultat resultat = service.recommander(
                2L, demande(5, "500")
        );

        assertEquals(5, resultat.quantiteDemandee());
        assertEquals(2, resultat.quantiteProposee());
        assertEquals(3, resultat.quantiteManquante());
    }

    // ==========================================
    // TEST 7 : Elimination des doublons
    // ==========================================

    @Test
    void doitIgnorerArticlesDupliques() {

        simulerOffres(List.of(
                article(1L, "10", "20"),
                article(1L, "10", "20"),
                article(2L, "15", "30")
        ));

        Resultat resultat = service.recommander(
                2L, demande(3, "500")
        );

        assertEquals(2, resultat.quantiteProposee());
        assertEquals(1, resultat.quantiteManquante());

        assertEquals(
                0,
                new BigDecimal("75")
                        .compareTo(resultat.coutLocation())
        );
    }

    // ==========================================
    // TEST 8 : Location une seule journee
    // ==========================================

    @Test
    void doitAccepterLocationUneJournee() {

        fin = debut;

        simulerOffres(List.of(
                article(1L, "10", "20")
        ));

        Resultat resultat = service.recommander(
                2L, demande(1, "100")
        );

        assertEquals(1, resultat.nombreJours());

        assertEquals(
                0,
                new BigDecimal("10")
                        .compareTo(resultat.coutLocation())
        );
    }

    // ==========================================
    // TEST 9 : Dates incoherentes
    // ==========================================

    @Test
    void doitRefuserDatesInvalides() {

        fin = debut.minusDays(1);

        verifierErreur(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(marketplaceClient);
        verifyNoInteractions(lieuService);
    }

    // ==========================================
    // TEST 10 : Lieu inexistant
    // ==========================================

    @Test
    void doitRefuserLieuInexistant() {

        doThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Lieu introuvable"
        )).when(lieuService).afficherLieuParId(999L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.recommander(
                        999L, demande(2, "100")
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verifyNoInteractions(marketplaceClient);
    }

    // ==========================================
    // TEST 11 : Caution absente
    // ==========================================

    @Test
    void doitAccepterCautionNull() {

        simulerOffres(List.of(
                article(1L, "10", null),
                article(2L, "15", "30")
        ));

        Resultat resultat = service.recommander(
                2L, demande(2, "100")
        );

        assertEquals(2, resultat.quantiteProposee());

        assertEquals(
                0,
                new BigDecimal("30")
                        .compareTo(resultat.cautionTotale())
        );
    }

    // ==========================================
    // TEST 12 : Prix negatif
    // ==========================================

    @Test
    void doitRefuserPrixNegatif() {

        simulerOffres(List.of(
                article(1L, "-10", "20")
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 13 : Caution negative
    // ==========================================

    @Test
    void doitRefuserCautionNegative() {

        simulerOffres(List.of(
                article(1L, "10", "-20")
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 14 : Reponse Marketplace null
    // ==========================================

    @Test
    void doitRefuserReponseMarketplaceNull() {

        simulerOffres(null);

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 15 : Marketplace indisponible
    // ==========================================

    @Test
    void doitGererMarketplaceIndisponible() {

        simulerErreur(
                mock(FeignException.ServiceUnavailable.class)
        );

        verifierErreur(HttpStatus.SERVICE_UNAVAILABLE);
    }

    // ==========================================
    // TEST 16 : Erreur interne Marketplace
    // ==========================================

    @Test
    void doitGererErreurInterneMarketplace() {

        simulerErreur(
                mock(FeignException.InternalServerError.class)
        );

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 17 : Articles gratuits
    // ==========================================

    @Test
    void doitAccepterArticlesGratuits() {

        simulerOffres(List.of(
                article(1L, "0", "0"),
                article(2L, "10", "20")
        ));

        Resultat resultat = service.recommander(
                2L, demande(2, "0")
        );

        assertEquals(1, resultat.quantiteProposee());
        assertEquals(1, resultat.quantiteManquante());
        assertEquals(BigDecimal.ZERO, resultat.coutLocation());
    }

    // ==========================================
    // TEST 18 : Nettoyage du mot-cle
    // ==========================================

    @Test
    void doitNettoyerMotCle() {

        simulerOffres(List.of());

        Demande demande = new Demande(
                "  tente  ",
                2,
                debut,
                fin,
                new BigDecimal("100")
        );

        service.recommander(2L, demande);

        verify(marketplaceClient)
                .rechercherDisponibles(
                        "tente", debut, fin
                );
    }

    // ==========================================
    // TEST 19 : Article null
    // ==========================================

    @Test
    void doitRefuserArticleNull() {

        simulerOffres(
                Collections.singletonList(null)
        );

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 20 : Identifiant null
    // ==========================================

    @Test
    void doitRefuserIdentifiantNull() {

        simulerOffres(List.of(
                article(null, "10", "20")
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 21 : Identifiant zero
    // ==========================================

    @Test
    void doitRefuserIdentifiantZero() {

        simulerOffres(List.of(
                article(0L, "10", "20")
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 22 : Identifiant negatif
    // ==========================================

    @Test
    void doitRefuserIdentifiantNegatif() {

        simulerOffres(List.of(
                article(-1L, "10", "20")
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 23 : Nom null
    // ==========================================

    @Test
    void doitRefuserNomNull() {

        simulerOffres(List.of(
                new MaterielDisponibleDto(
                        1L,
                        null,
                        new BigDecimal("10"),
                        new BigDecimal("20")
                )
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 24 : Nom vide
    // ==========================================

    @Test
    void doitRefuserNomVide() {

        simulerOffres(List.of(
                new MaterielDisponibleDto(
                        1L,
                        "   ",
                        new BigDecimal("10"),
                        new BigDecimal("20")
                )
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 25 : Prix null
    // ==========================================

    @Test
    void doitRefuserPrixNull() {

        simulerOffres(List.of(
                new MaterielDisponibleDto(
                        1L,
                        "Tente",
                        null,
                        new BigDecimal("20")
                )
        ));

        verifierErreur(HttpStatus.BAD_GATEWAY);
    }

    // ==========================================
    // TEST 26 : Timeout Marketplace
    // ==========================================

    @Test
    void doitGererTimeoutMarketplace() {

        simulerErreur(
                new NoFallbackAvailableException(
                        "Timeout Marketplace",
                        new TimeoutException(
                                "Delai depasse"
                        )
                )
        );

        verifierErreur(HttpStatus.SERVICE_UNAVAILABLE);
    }

    // ==========================================
    // TEST 27 : Circuit Breaker ouvert
    // ==========================================

    @Test
    void doitGererCircuitBreakerOuvert() {

        CallNotPermittedException erreur =
                mock(CallNotPermittedException.class);

        simulerErreur(
                new NoFallbackAvailableException(
                        "Circuit Breaker ouvert",
                        erreur
                )
        );

        verifierErreur(HttpStatus.SERVICE_UNAVAILABLE);
    }

    // ==========================================
    // TEST 28 : Erreur de connexion Feign
    // ==========================================

    @Test
    void doitGererErreurConnexionFeign() {

        RetryableException erreur =
                mock(RetryableException.class);

        simulerErreur(erreur);

        verifierErreur(HttpStatus.SERVICE_UNAVAILABLE);
    }
}