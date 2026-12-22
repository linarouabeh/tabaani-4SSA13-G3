package tn.esprit.tabaani.lieux.services;

import org.springframework.stereotype.Component;
import tn.esprit.tabaani.lieux.dto.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class OptimiseurTransport {

    private static final String LOCATION = "LOCATION";
    private static final String COVOITURAGE = "COVOITURAGE";

    private record Etat(
            int personnes,
            int conducteurs,
            int vehicules,
            LocalDateTime arrivee
    ) {
    }

    private record Combinaison(
            List<OptionTransportDto> options,
            BigDecimal cout,
            BigDecimal caution
    ) {
    }

    public List<SolutionTransportDto> optimiser(
            OptimisationTransportRequest demande,
            List<OptionTransportDto> offres
    ) {

        Map<Etat, Combinaison> solutions = new HashMap<>();

        Etat initial = new Etat(
                0,
                0,
                0,
                demande.departMin()
        );

        solutions.put(
                initial,
                new Combinaison(
                        List.of(),
                        BigDecimal.ZERO,
                        BigDecimal.ZERO
                )
        );

        Set<String> offresTraitees = new HashSet<>();

        for (OptionTransportDto offre : offres) {

            if (!offreValide(offre, demande)) {
                continue;
            }

            String identifiant =
                    offre.typeTransport() + ":" + offre.offreId();

            if (!offresTraitees.add(identifiant)) {
                continue;
            }

            Map<Etat, Combinaison> nouvellesSolutions =
                    new HashMap<>(solutions);

            for (Map.Entry<Etat, Combinaison> entree
                    : solutions.entrySet()) {

                Etat etat = entree.getKey();
                Combinaison combinaison = entree.getValue();

                int placesRestantes =
                        demande.nombrePersonnes() - etat.personnes();

                int maximum = Math.min(
                        offre.capacite(),
                        placesRestantes
                );

                for (int places = 1; places <= maximum; places++) {

                    boolean location =
                            LOCATION.equals(offre.typeTransport());

                    int conducteurs = etat.conducteurs()
                            + (location ? 1 : 0);

                    if (conducteurs >
                            demande.nombreConducteursDisponibles()) {
                        continue;
                    }

                    if (!demande.autoriserSeparationGroupe()
                            && etat.vehicules() >= 1) {
                        continue;
                    }

                    BigDecimal coutOffre = location
                            ? offre.cout()
                            : offre.cout().multiply(
                            BigDecimal.valueOf(places)
                    );

                    BigDecimal coutTotal =
                            combinaison.cout().add(coutOffre);

                    if (coutTotal.compareTo(demande.budget()) > 0) {
                        continue;
                    }

                    BigDecimal cautionTotale =
                            combinaison.caution().add(offre.caution());

                    LocalDateTime arrivee =
                            offre.heureArrivee().isAfter(etat.arrivee())
                                    ? offre.heureArrivee()
                                    : etat.arrivee();

                    Etat nouvelEtat = new Etat(
                            etat.personnes() + places,
                            conducteurs,
                            etat.vehicules() + 1,
                            arrivee
                    );

                    OptionTransportDto optionChoisie =
                            new OptionTransportDto(
                                    offre.offreId(),
                                    offre.typeTransport(),
                                    offre.description(),
                                    offre.capacite(),
                                    places,
                                    coutOffre,
                                    offre.caution(),
                                    offre.heureDepart(),
                                    offre.heureArrivee()
                            );

                    List<OptionTransportDto> options =
                            new ArrayList<>(combinaison.options());

                    options.add(optionChoisie);

                    Combinaison nouvelleCombinaison =
                            new Combinaison(
                                    List.copyOf(options),
                                    coutTotal,
                                    cautionTotale
                            );

                    Combinaison existante =
                            nouvellesSolutions.get(nouvelEtat);

                    if (existante == null
                            || coutTotal.compareTo(existante.cout()) < 0
                            || (coutTotal.compareTo(existante.cout()) == 0
                            && cautionTotale.compareTo(
                            existante.caution()) < 0)) {

                        nouvellesSolutions.put(
                                nouvelEtat,
                                nouvelleCombinaison
                        );
                    }
                }
            }

            solutions = nouvellesSolutions;
        }

        return solutions.entrySet()
                .stream()
                .filter(entree ->
                        entree.getKey().personnes()
                                == demande.nombrePersonnes())
                .map(entree -> construireSolution(
                        entree.getKey(),
                        entree.getValue()
                ))
                .sorted(comparateur(demande.preference()))
                .toList();
    }

    private boolean offreValide(
            OptionTransportDto offre,
            OptimisationTransportRequest demande
    ) {

        if (offre == null
                || offre.offreId() == null
                || offre.capacite() == null
                || offre.capacite() <= 0
                || offre.cout() == null
                || offre.cout().signum() < 0
                || offre.caution() == null
                || offre.caution().signum() < 0
                || offre.heureDepart() == null
                || offre.heureArrivee() == null) {

            return false;
        }

        if (!LOCATION.equals(offre.typeTransport())
                && !COVOITURAGE.equals(offre.typeTransport())) {
            return false;
        }

        return !offre.heureDepart().isBefore(demande.departMin())
                && !offre.heureArrivee().isAfter(demande.arriveeMax())
                && offre.heureArrivee().isAfter(offre.heureDepart());
    }

    private SolutionTransportDto construireSolution(
            Etat etat,
            Combinaison combinaison
    ) {

        boolean contientLocation = combinaison.options()
                .stream()
                .anyMatch(option ->
                        LOCATION.equals(option.typeTransport()));

        boolean contientCovoiturage = combinaison.options()
                .stream()
                .anyMatch(option ->
                        COVOITURAGE.equals(option.typeTransport()));

        String typeSolution;

        if (contientLocation && contientCovoiturage) {
            typeSolution = "MIXTE";
        } else if (contientLocation) {
            typeSolution = LOCATION;
        } else {
            typeSolution = COVOITURAGE;
        }

        BigDecimal coutParPersonne = combinaison.cout()
                .divide(
                        BigDecimal.valueOf(etat.personnes()),
                        2,
                        RoundingMode.HALF_UP
                );

        String justification = String.format(
                "Transport de %d personne(s) avec %d véhicule(s), "
                        + "pour un coût total de %s DT.",
                etat.personnes(),
                etat.vehicules(),
                combinaison.cout().toPlainString()
        );

        return new SolutionTransportDto(
                typeSolution,
                combinaison.options(),
                etat.vehicules(),
                etat.personnes(),
                combinaison.cout(),
                coutParPersonne,
                combinaison.caution(),
                etat.arrivee(),
                justification
        );
    }

    private Comparator<SolutionTransportDto> comparateur(
            PreferenceTransport preference
    ) {

        Comparator<SolutionTransportDto> parCout =
                Comparator.comparing(
                        SolutionTransportDto::coutTotal
                );

        Comparator<SolutionTransportDto> parArrivee =
                Comparator.comparing(
                        SolutionTransportDto::heureArrivee
                );

        Comparator<SolutionTransportDto> parVehicules =
                Comparator.comparingInt(
                        SolutionTransportDto::nombreVehicules
                );

        return switch (preference) {

            case ECONOMIQUE ->
                    parCout
                            .thenComparing(parVehicules)
                            .thenComparing(parArrivee);

            case PLUS_RAPIDE ->
                    parArrivee
                            .thenComparing(parCout)
                            .thenComparing(parVehicules);

            case GROUPE_ENSEMBLE ->
                    Comparator.comparingInt(
                                    (SolutionTransportDto solution) ->
                                            solution.nombreVehicules() == 1
                                                    ? 0 : 1
                            ).thenComparing(parCout)
                            .thenComparing(parVehicules);

            case MOINS_DE_VEHICULES ->
                    parVehicules
                            .thenComparing(parCout)
                            .thenComparing(parArrivee);
        };
    }
}