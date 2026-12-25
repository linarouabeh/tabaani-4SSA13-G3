package tn.esprit.tabaani.lieux.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RemplacementLieuRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private List<RemplacementLieuRequest.AccesLieu> accesValides() {

        return List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", 10, 20
                )
        );
    }

    private RemplacementLieuRequest creerDemande(
            Long voyageId,
            Long precedente,
            Long concernee,
            Long suivante,
            String ville,
            Integer personnes,
            Integer duree,
            BigDecimal budget,
            List<RemplacementLieuRequest.AccesLieu> acces
    ) {

        return new RemplacementLieuRequest(
                voyageId,
                precedente,
                concernee,
                suivante,
                ville,
                personnes,
                duree,
                budget,
                acces
        );
    }

    private void verifierInvalide(
            RemplacementLieuRequest demande,
            String propriete
    ) {

        assertTrue(
                validator.validate(demande)
                        .stream()
                        .anyMatch(v -> v.getPropertyPath()
                                .toString()
                                .contains(propriete))
        );
    }

    @Test
    void demandeValide() {

        var demande = creerDemande(
                100L, 10L, 11L, 12L,
                "Tunis", 3, 60,
                new BigDecimal("100"),
                accesValides()
        );

        assertTrue(validator.validate(demande).isEmpty());
    }

    @Test
    void voyageIdNull() {

        verifierInvalide(
                creerDemande(
                        null, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "voyageId"
        );
    }

    @Test
    void voyageIdNegatif() {

        verifierInvalide(
                creerDemande(
                        -1L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "voyageId"
        );
    }

    @Test
    void etapesIdentiques() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 10L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "etapesDistinctes"
        );
    }

    @Test
    void etapeSuivanteIdentique() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 10L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "etapesDistinctes"
        );
    }

    @Test
    void etapeConcerneeIdentiqueSuivante() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 11L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "etapesDistinctes"
        );
    }

    @Test
    void villeDepartVide() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        " ", 3, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "villeDepart"
        );
    }

    @Test
    void nombrePersonnesZero() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 0, 60,
                        BigDecimal.TEN, accesValides()
                ),
                "nombrePersonnes"
        );
    }

    @Test
    void dureeVisiteNegative() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, -60,
                        BigDecimal.TEN, accesValides()
                ),
                "dureeVisiteMinutes"
        );
    }

    @Test
    void budgetNegatif() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        new BigDecimal("-10"),
                        accesValides()
                ),
                "budgetTransport"
        );
    }

    @Test
    void budgetZeroAutorise() {

        var demande = creerDemande(
                100L, 10L, 11L, 12L,
                "Tunis", 3, 60,
                BigDecimal.ZERO, accesValides()
        );

        assertTrue(validator.validate(demande).isEmpty());
    }

    @Test
    void listeAccesVide() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, List.of()
                ),
                "accesLieux"
        );
    }

    @Test
    void listeAccesNull() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, null
                ),
                "accesLieux"
        );
    }

    @Test
    void accesDupliques() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", 10, 20
                ),
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Tunis", 15, 25
                )
        );

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, acces
                ),
                "accesUniques"
        );
    }

    @Test
    void accesContenantNull() {

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN,
                        Arrays.asList(
                                accesValides().get(0), null
                        )
                ),
                "accesLieux"
        );
    }

    @Test
    void accesLieuIdInvalide() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        -2L, "Ariana", 10, 20
                )
        );

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, acces
                ),
                "lieuId"
        );
    }

    @Test
    void destinationVide() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "", 10, 20
                )
        );

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, acces
                ),
                "villeDestination"
        );
    }

    @Test
    void dureeAccesNegative() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", -10, 20
                )
        );

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, acces
                ),
                "trajetArriveeVersLieuMinutes"
        );
    }

    @Test
    void dureeTrajetSuivantNegative() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", 10, -20
                )
        );

        verifierInvalide(
                creerDemande(
                        100L, 10L, 11L, 12L,
                        "Tunis", 3, 60,
                        BigDecimal.TEN, acces
                ),
                "trajetVersEtapeSuivanteMinutes"
        );
    }

    @Test
    void dureesAccesZeroAutorisees() {

        var acces = List.of(
                new RemplacementLieuRequest.AccesLieu(
                        2L, "Ariana", 0, 0
                )
        );

        var demande = creerDemande(
                100L, 10L, 11L, 12L,
                "Tunis", 3, 60,
                BigDecimal.TEN, acces
        );

        assertTrue(validator.validate(demande).isEmpty());
    }
}