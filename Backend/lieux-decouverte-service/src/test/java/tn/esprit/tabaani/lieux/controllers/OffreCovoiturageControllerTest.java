
package tn.esprit.tabaani.lieux.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import tn.esprit.tabaani.lieux.dto.TrajetEvent;
import tn.esprit.tabaani.lieux.entities.OffreCovoiturage;
import tn.esprit.tabaani.lieux.services.OffreCovoiturageService;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Type.*;
import static tn.esprit.tabaani.lieux.dto.TrajetEvent.Statut.*;

class OffreCovoiturageControllerTest {

    private MockMvc mockMvc;
    private OffreCovoiturageService offreService;

    private static final String BASE =
            "/api/offres-covoiturage";

    private static final LocalDateTime DEPART =
            LocalDateTime.of(2030, 6, 15, 8, 0);

    private static final LocalDateTime ARRIVEE =
            DEPART.plusHours(3);

    private static final LocalDateTime DEPART_MIN =
            DEPART.minusHours(1);

    private static final LocalDateTime ARRIVEE_MAX =
            ARRIVEE.plusHours(1);

    private static final BigDecimal BUDGET =
            new BigDecimal("100.00");

    @BeforeEach
    void initialiser() {

        offreService =
                mock(OffreCovoiturageService.class);

        OffreCovoiturageController controller =
                new OffreCovoiturageController(offreService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .build();
    }

    private OffreCovoiturage offre(
            Long trajetId,
            String prix
    ) {

        return new OffreCovoiturage(
                new TrajetEvent(
                        UUID.randomUUID(),
                        TRAJET_CREE,
                        trajetId,
                        "Tunis",
                        "Tabarka",
                        DEPART,
                        ARRIVEE,
                        5,
                        new BigDecimal(prix),
                        PROGRAMME,
                        true,
                        null,
                        Instant.parse(
                                "2026-12-25T10:00:00Z"
                        ),
                        1,
                        127L
                )
        );
    }

    private OffreCovoiturage offreAnnulee() {

        return new OffreCovoiturage(
                new TrajetEvent(
                        UUID.randomUUID(),
                        TRAJET_ANNULE,
                        42L,
                        "Tunis",
                        "Tabarka",
                        DEPART,
                        ARRIVEE,
                        5,
                        new BigDecimal("25.00"),
                        ANNULE,
                        false,
                        "ANNULE",
                        Instant.now(),
                        1,
                        130L
                )
        );
    }

    private OffreCovoiturage offreSupprimee() {

        return new OffreCovoiturage(
                new TrajetEvent(
                        UUID.randomUUID(),
                        TRAJET_SUPPRIME,
                        42L,
                        "Tunis",
                        "Tabarka",
                        DEPART,
                        ARRIVEE,
                        5,
                        new BigDecimal("25.00"),
                        PROGRAMME,
                        false,
                        "SUPPRIME",
                        Instant.now(),
                        1,
                        150L
                )
        );
    }

    private void preparerRecherche(
            List<OffreCovoiturage> offres
    ) {

        when(offreService.rechercherOffres(
                anyString(),
                anyString(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any(BigDecimal.class)
        )).thenReturn(offres);
    }

    private MockHttpServletRequestBuilder recherche() {

        return get(BASE + "/recommandations")
                .param("depart", "Tunis")
                .param("destination", "Tabarka")
                .param("nombrePersonnes", "3")
                .param(
                        "departMin",
                        DEPART_MIN.toString()
                )
                .param(
                        "arriveeMax",
                        ARRIVEE_MAX.toString()
                )
                .param("budget", "100.00");
    }

    private MockHttpServletRequestBuilder rechercheSans(
            String parametre
    ) {

        MockHttpServletRequestBuilder requete =
                get(BASE + "/recommandations");

        String[][] parametres = {
                {"depart", "Tunis"},
                {"destination", "Tabarka"},
                {"nombrePersonnes", "3"},
                {"departMin", DEPART_MIN.toString()},
                {"arriveeMax", ARRIVEE_MAX.toString()},
                {"budget", "100.00"}
        };

        for (String[] valeur : parametres) {

            if (!valeur[0].equals(parametre)) {

                requete.param(valeur[0], valeur[1]);
            }
        }

        return requete;
    }

    private MockHttpServletRequestBuilder rechercheAvec(
            String parametre,
            String valeur
    ) {

        return rechercheSans(parametre)
                .param(parametre, valeur);
    }

    // ==========================================
    // Recommandations valides
    // ==========================================

    @Test
    void recommandationUneOffre() throws Exception {

        preparerRecherche(List.of(
                offre(42L, "25.00")
        ));

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.solutionTrouvee"
                ).value(true))

                .andExpect(jsonPath(
                        "$.nombreOffres"
                ).value(1))

                .andExpect(jsonPath(
                        "$.meilleureOffre.trajetId"
                ).value(42))

                .andExpect(jsonPath(
                        "$.offres.length()"
                ).value(1));
    }

    @Test
    void coutTotalCorrectementCalcule() throws Exception {

        preparerRecherche(List.of(
                offre(42L, "25.00")
        ));

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.meilleureOffre.prixParPlace"
                ).value(25.0))

                .andExpect(jsonPath(
                        "$.meilleureOffre.coutTotal"
                ).value(75.0))

                .andExpect(jsonPath(
                        "$.offres[0].coutTotal"
                ).value(75.0));
    }

    @Test
    void plusieursOffresConserventOrdreService()
            throws Exception {

        preparerRecherche(List.of(
                offre(42L, "10.00"),
                offre(43L, "20.00"),
                offre(44L, "30.00")
        ));

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.nombreOffres"
                ).value(3))

                .andExpect(jsonPath(
                        "$.meilleureOffre.trajetId"
                ).value(42))

                .andExpect(jsonPath(
                        "$.offres[0].trajetId"
                ).value(42))

                .andExpect(jsonPath(
                        "$.offres[1].trajetId"
                ).value(43))

                .andExpect(jsonPath(
                        "$.offres[2].trajetId"
                ).value(44));
    }

    @Test
    void aucuneOffreCompatibleRetourne200()
            throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.solutionTrouvee"
                ).value(false))

                .andExpect(jsonPath(
                        "$.nombreOffres"
                ).value(0))

                .andExpect(jsonPath(
                        "$.meilleureOffre"
                ).doesNotExist())

                .andExpect(jsonPath(
                        "$.offres.length()"
                ).value(0));
    }

    @Test
    void sourceDonneesCorrecte() throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.sourceDonnees"
                ).value("RABBITMQ_A1_POSTGRESQL"));
    }

    @Test
    void criteresPresentsDansReponse()
            throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.depart"
                ).value("Tunis"))

                .andExpect(jsonPath(
                        "$.destination"
                ).value("Tabarka"))

                .andExpect(jsonPath(
                        "$.nombrePersonnes"
                ).value(3))

                .andExpect(jsonPath(
                        "$.budget"
                ).value(100.0))

                .andExpect(jsonPath(
                        "$.departMin"
                ).exists())

                .andExpect(jsonPath(
                        "$.arriveeMax"
                ).exists());
    }

    @Test
    void criteresTransmisAuService()
            throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(recherche())
                .andExpect(status().isOk());

        verify(offreService).rechercherOffres(
                "Tunis",
                "Tabarka",
                3,
                DEPART_MIN,
                ARRIVEE_MAX,
                BUDGET
        );
    }

    @Test
    void espacesVillesRetiresDansReponse()
            throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(
                        rechercheAvec(
                                "depart",
                                "  Tunis  "
                        )
                )

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.depart"
                ).value("Tunis"));
    }

    @Test
    void messageSuccesCorrect() throws Exception {

        preparerRecherche(List.of(
                offre(42L, "25.00")
        ));

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.message"
                ).value(
                        "Offres compatibles trouvees "
                                + "dans les donnees locales."
                ));
    }

    @Test
    void messageAbsenceOffresCorrect()
            throws Exception {

        preparerRecherche(List.of());

        mockMvc.perform(recherche())

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.message"
                ).value(
                        "Aucune offre compatible "
                                + "dans les donnees locales."
                ));
    }

    // ==========================================
    // Parametres obligatoires
    // ==========================================

    @Test
    void departAbsentRetourne400()
            throws Exception {

        mockMvc.perform(rechercheSans("depart"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void destinationAbsenteRetourne400()
            throws Exception {

        mockMvc.perform(rechercheSans("destination"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void nombrePersonnesAbsentRetourne400()
            throws Exception {

        mockMvc.perform(
                        rechercheSans("nombrePersonnes")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void departMinAbsentRetourne400()
            throws Exception {

        mockMvc.perform(rechercheSans("departMin"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void arriveeMaxAbsenteRetourne400()
            throws Exception {

        mockMvc.perform(rechercheSans("arriveeMax"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void budgetAbsentRetourne400()
            throws Exception {

        mockMvc.perform(rechercheSans("budget"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    // ==========================================
    // Formats invalides
    // ==========================================

    @Test
    void nombrePersonnesNonNumeriqueRetourne400()
            throws Exception {

        mockMvc.perform(
                        rechercheAvec(
                                "nombrePersonnes",
                                "abc"
                        )
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void budgetNonNumeriqueRetourne400()
            throws Exception {

        mockMvc.perform(
                        rechercheAvec(
                                "budget",
                                "abc"
                        )
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void departMinInvalideRetourne400()
            throws Exception {

        mockMvc.perform(
                        rechercheAvec(
                                "departMin",
                                "date-invalide"
                        )
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void arriveeMaxInvalideRetourne400()
            throws Exception {

        mockMvc.perform(
                        rechercheAvec(
                                "arriveeMax",
                                "date-invalide"
                        )
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    // ==========================================
    // Erreurs metier
    // ==========================================

    @Test
    void nombrePersonnesZeroRetourne400()
            throws Exception {

        when(offreService.rechercherOffres(
                anyString(),
                anyString(),
                eq(0),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any(BigDecimal.class)
        )).thenThrow(
                new IllegalArgumentException(
                        "Nombre de personnes invalide."
                )
        );

        mockMvc.perform(
                        rechercheAvec(
                                "nombrePersonnes",
                                "0"
                        )
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void budgetNegatifRetourne400()
            throws Exception {

        when(offreService.rechercherOffres(
                anyString(),
                anyString(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(new BigDecimal("-10.00"))
        )).thenThrow(
                new IllegalArgumentException(
                        "Budget invalide."
                )
        );

        mockMvc.perform(
                        rechercheAvec(
                                "budget",
                                "-10.00"
                        )
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void creneauInverseRetourne400()
            throws Exception {

        when(offreService.rechercherOffres(
                anyString(),
                anyString(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any(BigDecimal.class)
        )).thenThrow(
                new IllegalArgumentException(
                        "Creneau invalide."
                )
        );

        mockMvc.perform(
                        rechercheAvec(
                                "arriveeMax",
                                DEPART_MIN
                                        .minusHours(1)
                                        .toString()
                        )
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void departVideRetourne400()
            throws Exception {

        when(offreService.rechercherOffres(
                eq(" "),
                anyString(),
                anyInt(),
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                any(BigDecimal.class)
        )).thenThrow(
                new IllegalArgumentException(
                        "Depart invalide."
                )
        );

        mockMvc.perform(
                        rechercheAvec("depart", " ")
                )
                .andExpect(status().isBadRequest());
    }

    // ==========================================
    // Consultation individuelle
    // ==========================================

    @Test
    void consultationOffreExistanteRetourne200()
            throws Exception {

        when(offreService.consulterOffre(42L))
                .thenReturn(Optional.of(
                        offre(42L, "25.00")
                ));

        mockMvc.perform(get(BASE + "/42"))

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.trajetId"
                ).value(42))

                .andExpect(jsonPath(
                        "$.depart"
                ).value("Tunis"))

                .andExpect(jsonPath(
                        "$.destination"
                ).value("Tabarka"))

                .andExpect(jsonPath(
                        "$.placesDisponibles"
                ).value(5))

                .andExpect(jsonPath(
                        "$.statut"
                ).value("PROGRAMME"))

                .andExpect(jsonPath(
                        "$.offreDisponible"
                ).value(true))

                .andExpect(jsonPath(
                        "$.supprime"
                ).value(false))

                .andExpect(jsonPath(
                        "$.derniereVersion"
                ).value(127));
    }

    @Test
    void consultationSansCalculCoutTotal()
            throws Exception {

        when(offreService.consulterOffre(42L))
                .thenReturn(Optional.of(
                        offre(42L, "25.00")
                ));

        mockMvc.perform(get(BASE + "/42"))

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.prixParPlace"
                ).value(25.0))

                .andExpect(jsonPath(
                        "$.coutTotal"
                ).doesNotExist());
    }

    @Test
    void consultationOffreAnnuleeRetourne200()
            throws Exception {

        when(offreService.consulterOffre(42L))
                .thenReturn(Optional.of(
                        offreAnnulee()
                ));

        mockMvc.perform(get(BASE + "/42"))

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.statut"
                ).value("ANNULE"))

                .andExpect(jsonPath(
                        "$.offreDisponible"
                ).value(false))

                .andExpect(jsonPath(
                        "$.supprime"
                ).value(false))

                .andExpect(jsonPath(
                        "$.motifIndisponibilite"
                ).value("ANNULE"))

                .andExpect(jsonPath(
                        "$.derniereVersion"
                ).value(130));
    }

    @Test
    void consultationOffreSupprimeeRetourne200()
            throws Exception {

        when(offreService.consulterOffre(42L))
                .thenReturn(Optional.of(
                        offreSupprimee()
                ));

        mockMvc.perform(get(BASE + "/42"))

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.supprime"
                ).value(true))

                .andExpect(jsonPath(
                        "$.offreDisponible"
                ).value(false))

                .andExpect(jsonPath(
                        "$.motifIndisponibilite"
                ).value("SUPPRIME"))

                .andExpect(jsonPath(
                        "$.statut"
                ).value("PROGRAMME"))

                .andExpect(jsonPath(
                        "$.derniereVersion"
                ).value(150));
    }

    @Test
    void consultationOffreInconnueRetourne404()
            throws Exception {

        when(offreService.consulterOffre(999L))
                .thenReturn(Optional.empty());

        mockMvc.perform(get(BASE + "/999"))
                .andExpect(status().isNotFound());

        verify(offreService).consulterOffre(999L);
    }

    @Test
    void consultationIdZeroRetourne400()
            throws Exception {

        when(offreService.consulterOffre(0L))
                .thenThrow(
                        new IllegalArgumentException(
                                "Identifiant invalide."
                        )
                );

        mockMvc.perform(get(BASE + "/0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultationIdNegatifRetourne400()
            throws Exception {

        when(offreService.consulterOffre(-42L))
                .thenThrow(
                        new IllegalArgumentException(
                                "Identifiant invalide."
                        )
                );

        mockMvc.perform(get(BASE + "/-42"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultationIdNonNumeriqueRetourne400()
            throws Exception {

        mockMvc.perform(get(BASE + "/abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(offreService);
    }

    @Test
    void consultationMetadonneesDisponibles()
            throws Exception {

        when(offreService.consulterOffre(42L))
                .thenReturn(Optional.of(
                        offre(42L, "25.00")
                ));

        mockMvc.perform(get(BASE + "/42"))

                .andExpect(status().isOk())

                .andExpect(jsonPath(
                        "$.dateEvenement"
                ).exists())

                .andExpect(jsonPath(
                        "$.dateSynchronisation"
                ).exists())

                .andExpect(jsonPath(
                        "$.dateDepart"
                ).exists())

                .andExpect(jsonPath(
                        "$.dateArriveeEstimee"
                ).exists());
    }
}
