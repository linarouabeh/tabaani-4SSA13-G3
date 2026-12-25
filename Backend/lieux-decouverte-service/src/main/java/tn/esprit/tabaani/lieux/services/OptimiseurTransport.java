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

    private static final int MAX_COMBINAISONS_PAR_ETAT = 4;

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
            BigDecimal caution,
            String signature
    ) {
    }

    private static final Comparator<Combinaison>
            COMPARATEUR_COMBINAISONS =
            Comparator.comparing(Combinaison::cout)
                    .thenComparing(Combinaison::caution)
                    .thenComparing(Combinaison::signature);

    public List<SolutionTransportDto> optimiser(
            OptimisationTransportRequest demande,
            List<OptionTransportDto> offres
    ) {

        Map<Etat, List<Combinaison>> solutions =
                new HashMap<>();

        Etat initial = new Etat(
                0,
                0,
                0,
                demande.departMin()
        );

        solutions.put(
                initial,
                List.of(
                        new Combinaison(
                                List.of(),
                                BigDecimal.ZERO,
                                BigDecimal.ZERO,
                                ""
                        )
                )
        );

        Set<String> offresTraitees = new HashSet<>();

        List<OptionTransportDto> offresValides =
                offres.stream()
                        .filter(offre ->
                                offreValide(offre, demande))
                        .sorted(
                                Comparator.comparing(
                                                OptionTransportDto::typeTransport
                                        )
                                        .thenComparing(
                                                OptionTransportDto::offreId
                                        )
                                        .thenComparing(
                                                OptionTransportDto::cout
                                        )
                                        .thenComparing(
                                                OptionTransportDto::caution
                                        )
                                        .thenComparing(
                                                OptionTransportDto::heureArrivee
                                        )
                                        .thenComparing(
                                                OptionTransportDto::heureDepart
                                        )
                                        .thenComparing(
                                                Comparator.comparingInt(
                                                        OptionTransportDto::capacite
                                                ).reversed()
                                        )
                                        .thenComparing(
                                                OptionTransportDto::description
                                        )
                        )
                        .toList();

        for (OptionTransportDto offre : offresValides) {

            String identifiant =
                    offre.typeTransport()
                            + ":"
                            + offre.offreId();

            if (!offresTraitees.add(identifiant)) {
                continue;
            }

            boolean location =
                    LOCATION.equals(offre.typeTransport());

            int capaciteMaximale = Math.min(
                    offre.capacite(),
                    demande.nombrePersonnes()
            );

            // Préparation des coûts et options une seule fois
            // pour chaque nombre de places.

            OptionTransportDto[] optionsPreparees =
                    new OptionTransportDto[
                            capaciteMaximale + 1
                            ];

            String[] signaturesPreparees =
                    new String[capaciteMaximale + 1];

            for (int places = 1;
                 places <= capaciteMaximale;
                 places++) {

                BigDecimal coutOffre = location
                        ? offre.cout()
                        : offre.cout().multiply(
                        BigDecimal.valueOf(places)
                );

                optionsPreparees[places] =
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

                signaturesPreparees[places] =
                        identifiant + ":" + places;
            }

            Map<Etat, List<Combinaison>> nouvellesSolutions =
                    new HashMap<>(solutions);

            for (Map.Entry<Etat, List<Combinaison>> entree
                    : solutions.entrySet()) {

                Etat etat = entree.getKey();

                int placesRestantes =
                        demande.nombrePersonnes()
                                - etat.personnes();

                if (placesRestantes <= 0) {
                    continue;
                }

                int conducteurs =
                        etat.conducteurs()
                                + (location ? 1 : 0);

                if (conducteurs >
                        demande.nombreConducteursDisponibles()) {
                    continue;
                }

                if (!demande.autoriserSeparationGroupe()
                        && etat.vehicules() >= 1) {
                    continue;
                }

                int maximum = Math.min(
                        capaciteMaximale,
                        placesRestantes
                );

                int minimum = 1;

                // Si le groupe ne peut pas se séparer,
                // seules les offres couvrant tout le groupe
                // sont intéressantes.

                if (!demande.autoriserSeparationGroupe()) {

                    if (maximum < placesRestantes) {
                        continue;
                    }

                    minimum = placesRestantes;
                }

                LocalDateTime arrivee =
                        offre.heureArrivee().isAfter(
                                etat.arrivee()
                        )
                                ? offre.heureArrivee()
                                : etat.arrivee();

                for (int places = minimum;
                     places <= maximum;
                     places++) {

                    OptionTransportDto optionChoisie =
                            optionsPreparees[places];

                    Etat nouvelEtat = new Etat(
                            etat.personnes() + places,
                            conducteurs,
                            etat.vehicules() + 1,
                            arrivee
                    );

                    for (Combinaison combinaison
                            : entree.getValue()) {

                        BigDecimal coutTotal =
                                combinaison.cout().add(
                                        optionChoisie.cout()
                                );

                        if (coutTotal.compareTo(
                                demande.budget()
                        ) > 0) {
                            continue;
                        }

                        BigDecimal cautionTotale =
                                combinaison.caution().add(
                                        optionChoisie.caution()
                                );

                        List<Combinaison> existantes =
                                nouvellesSolutions.getOrDefault(
                                        nouvelEtat,
                                        List.of()
                                );

                        // Élimination rapide d'une combinaison
                        // moins intéressante que les quatre
                        // combinaisons déjà conservées.

                        if (existantes.size()
                                >= MAX_COMBINAISONS_PAR_ETAT) {

                            Combinaison derniere =
                                    existantes.get(
                                            existantes.size() - 1
                                    );

                            int comparaisonCout =
                                    coutTotal.compareTo(
                                            derniere.cout()
                                    );

                            if (comparaisonCout > 0) {
                                continue;
                            }

                            if (comparaisonCout == 0
                                    && cautionTotale.compareTo(
                                    derniere.caution()
                            ) > 0) {

                                continue;
                            }
                        }

                        String nouvelleSignature =
                                combinaison.signature().isEmpty()
                                        ? signaturesPreparees[places]
                                        : combinaison.signature()
                                        + "|"
                                        + signaturesPreparees[places];

                        ajouterCombinaison(
                                nouvellesSolutions,
                                nouvelEtat,
                                combinaison,
                                optionChoisie,
                                coutTotal,
                                cautionTotale,
                                nouvelleSignature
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
                .flatMap(entree ->
                        entree.getValue()
                                .stream()
                                .map(combinaison ->
                                        construireSolution(
                                                entree.getKey(),
                                                combinaison
                                        )
                                )
                )
                .sorted(comparateur(demande.preference()))
                .toList();
    }

    // Insertion ordonnée sans retrier toute la liste

    private void ajouterCombinaison(
            Map<Etat, List<Combinaison>> solutions,
            Etat etat,
            Combinaison precedente,
            OptionTransportDto optionChoisie,
            BigDecimal cout,
            BigDecimal caution,
            String signature
    ) {

        List<Combinaison> existantes =
                solutions.getOrDefault(
                        etat,
                        List.of()
                );

        int position = 0;

        for (Combinaison existante : existantes) {

            if (existante.signature().equals(signature)) {
                return;
            }

            int comparaison =
                    cout.compareTo(existante.cout());

            if (comparaison == 0) {

                comparaison = caution.compareTo(
                        existante.caution()
                );
            }

            if (comparaison == 0) {

                comparaison = signature.compareTo(
                        existante.signature()
                );
            }

            if (comparaison < 0) {
                break;
            }

            position++;
        }

        if (position >= MAX_COMBINAISONS_PAR_ETAT) {
            return;
        }

        // Création de la liste des options uniquement
        // si la combinaison sera réellement conservée.

        List<OptionTransportDto> options =
                new ArrayList<>(
                        precedente.options()
                );

        options.add(optionChoisie);

        Combinaison nouvelle =
                new Combinaison(
                        List.copyOf(options),
                        cout,
                        caution,
                        signature
                );

        List<Combinaison> resultat =
                new ArrayList<>(existantes);

        resultat.add(position, nouvelle);

        if (resultat.size()
                > MAX_COMBINAISONS_PAR_ETAT) {

            resultat.remove(resultat.size() - 1);
        }

        solutions.put(
                etat,
                List.copyOf(resultat)
        );
    }

    // Validation des offres

    private boolean offreValide(
            OptionTransportDto offre,
            OptimisationTransportRequest demande
    ) {

        if (offre == null
                || offre.offreId() == null
                || offre.offreId() <= 0
                || offre.description() == null
                || offre.description().isBlank()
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

        return !offre.heureDepart().isBefore(
                demande.departMin()
        )

                && !offre.heureArrivee().isAfter(
                demande.arriveeMax()
        )

                && offre.heureArrivee().isAfter(
                offre.heureDepart()
        );
    }

    // Signature déterministe pour le classement final

    private String signature(
            List<OptionTransportDto> options
    ) {

        StringJoiner joiner = new StringJoiner("|");

        for (OptionTransportDto option : options) {

            joiner.add(
                    option.typeTransport()
                            + ":"
                            + option.offreId()
                            + ":"
                            + option.personnesAffectees()
            );
        }

        return joiner.toString();
    }

    // Construction d'une solution finale

    private SolutionTransportDto construireSolution(
            Etat etat,
            Combinaison combinaison
    ) {

        boolean contientLocation = false;
        boolean contientCovoiturage = false;

        for (OptionTransportDto option
                : combinaison.options()) {

            if (LOCATION.equals(option.typeTransport())) {

                contientLocation = true;

            } else if (
                    COVOITURAGE.equals(option.typeTransport())
            ) {

                contientCovoiturage = true;
            }
        }

        String typeSolution;

        if (contientLocation && contientCovoiturage) {

            typeSolution = "MIXTE";

        } else if (contientLocation) {

            typeSolution = LOCATION;

        } else {

            typeSolution = COVOITURAGE;
        }

        BigDecimal coutParPersonne =
                combinaison.cout().divide(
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

    // Classement selon la préférence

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

        Comparator<SolutionTransportDto> parCaution =
                Comparator.comparing(
                        SolutionTransportDto::cautionTotale
                );

        Comparator<SolutionTransportDto> classement =
                switch (preference) {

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
                                    )
                                    .thenComparing(parCout)
                                    .thenComparing(parVehicules)
                                    .thenComparing(parArrivee);

                    case MOINS_DE_VEHICULES ->
                            parVehicules
                                    .thenComparing(parCout)
                                    .thenComparing(parArrivee);
                };

        return classement
                .thenComparing(parCaution)
                .thenComparing(solution ->
                        signature(solution.options())
                );
    }
}