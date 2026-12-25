package tn.esprit.tabaani.lieux.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class OptimisationTransportRequestTest {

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

    private OptimisationTransportRequest demande(
            int personnes,
            int conducteurs,
            LocalDateTime depart,
            LocalDateTime arrivee,
            LocalDateTime retour,
            BigDecimal budget
    ) {

        return new OptimisationTransportRequest(
                "Tunis",
                "Tabarka",
                personnes,
                depart,
                arrivee,
                retour,
                150,
                budget,
                conducteurs,
                PreferenceTransport.ECONOMIQUE,
                true
        );
    }

    private OptimisationTransportRequest demandeStandard(
            int personnes,
            int conducteurs
    ) {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        return demande(
                personnes,
                conducteurs,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                new BigDecimal("200")
        );
    }

    // TEST 1 : demande valide

    @Test
    void doitAccepterDemandeValide() {

        assertTrue(
                validator.validate(
                        demandeStandard(7, 1)
                ).isEmpty()
        );
    }

    // TEST 2 : groupe de 50 personnes

    @Test
    void doitAccepterGroupeDe50Personnes() {

        assertTrue(
                validator.validate(
                        demandeStandard(50, 5)
                ).isEmpty()
        );
    }

    // TEST 3 : groupe supérieur à 50 personnes

    @Test
    void doitRefuserGroupeSuperieurA50() {

        var violations = validator.validate(
                demandeStandard(51, 5)
        );

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath()
                        .toString()
                        .equals("nombrePersonnes")
        ));
    }

    // TEST 4 : groupe vide

    @Test
    void doitRefuserGroupeVide() {

        assertFalse(
                validator.validate(
                        demandeStandard(0, 0)
                ).isEmpty()
        );
    }

    // TEST 5 : trop de conducteurs

    @Test
    void doitRefuserTropDeConducteurs() {

        var violations = validator.validate(
                demandeStandard(3, 4)
        );

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath()
                        .toString()
                        .equals("nombreConducteursValide")
        ));
    }

    // TEST 6 : conducteurs négatifs

    @Test
    void doitRefuserConducteursNegatifs() {

        assertFalse(
                validator.validate(
                        demandeStandard(3, -1)
                ).isEmpty()
        );
    }

    // TEST 7 : aucun conducteur

    @Test
    void doitAccepterAucunConducteur() {

        assertTrue(
                validator.validate(
                        demandeStandard(3, 0)
                ).isEmpty()
        );
    }

    // TEST 8 : arrivée avant départ

    @Test
    void doitRefuserArriveeAvantDepart() {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        var requete = demande(
                3, 1,
                depart,
                depart.minusHours(1),
                depart.plusHours(10),
                new BigDecimal("200")
        );

        assertFalse(
                validator.validate(requete).isEmpty()
        );
    }

    // TEST 9 : retour avant arrivée

    @Test
    void doitRefuserRetourAvantArrivee() {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        var requete = demande(
                3, 1,
                depart,
                depart.plusHours(5),
                depart.plusHours(3),
                new BigDecimal("200")
        );

        assertFalse(
                validator.validate(requete).isEmpty()
        );
    }

    // TEST 10 : départ dans le passé

    @Test
    void doitRefuserDepartDansPasse() {

        LocalDateTime depart =
                LocalDateTime.now().minusDays(1);

        var requete = demande(
                3, 1,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                new BigDecimal("200")
        );

        assertFalse(
                validator.validate(requete).isEmpty()
        );
    }

    // TEST 11 : budget négatif

    @Test
    void doitRefuserBudgetNegatif() {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        var requete = demande(
                3, 1,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                new BigDecimal("-100")
        );

        assertFalse(
                validator.validate(requete).isEmpty()
        );
    }

    // TEST 12 : budget nul

    @Test
    void doitAccepterBudgetZero() {

        LocalDateTime depart =
                LocalDateTime.now().plusDays(10);

        var requete = demande(
                3, 0,
                depart,
                depart.plusHours(5),
                depart.plusHours(13),
                BigDecimal.ZERO
        );

        assertTrue(
                validator.validate(requete).isEmpty()
        );
    }
}