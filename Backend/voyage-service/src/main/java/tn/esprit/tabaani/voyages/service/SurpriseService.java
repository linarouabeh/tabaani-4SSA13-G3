package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.client.LieuxClient;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.SurpriseRequest;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.SurpriseResponse;
import tn.esprit.tabaani.voyages.entity.Etape;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * F2 - Generateur de "voyage surprise" (Lieux).
 * Choisit les lieux d'une region, les repartit par jour (6 h max, les plus proches ensemble)
 * et reste dans le budget grace aux prix d'entree.
 */
@Service
@Transactional
public class SurpriseService {

    private static final int MINUTES_MAX_PAR_JOUR = 6 * 60;
    private static final BigDecimal FORFAIT_TRANSPORT_PAR_JOUR = BigDecimal.valueOf(30);

    private final LieuxClient lieuxClient;
    private final VoyageRepository voyageRepository;

    public SurpriseService(LieuxClient lieuxClient, VoyageRepository voyageRepository) {
        this.lieuxClient = lieuxClient;
        this.voyageRepository = voyageRepository;
    }

    public SurpriseResponse generer(SurpriseRequest req) {
        if (req.region() == null || req.region().isBlank()) throw new IllegalArgumentException("region est obligatoire");
        if (req.nombreJours() == null || req.nombreJours() < 1) throw new IllegalArgumentException("nombreJours doit etre >= 1");
        if (req.budgetMax() == null || req.budgetMax().signum() <= 0) throw new IllegalArgumentException("budgetMax doit etre > 0");

        int jours = req.nombreJours();
        String region = req.region().trim();

        // 1. Lieux de la region (OpenFeign)
        List<LieuDto> restants = new ArrayList<>(lieuxClient.getAll().stream()
                .filter(l -> correspond(l, region))
                .toList());
        if (restants.isEmpty()) {
            throw new IllegalArgumentException("Aucun lieu trouve pour la region '" + region + "'");
        }
        boolean demo = restants.stream().anyMatch(LieuDto::isDemo);

        BigDecimal transport = FORFAIT_TRANSPORT_PAR_JOUR.multiply(BigDecimal.valueOf(jours));
        BigDecimal budgetEntrees = req.budgetMax().subtract(transport);
        if (budgetEntrees.signum() < 0) {
            throw new IllegalArgumentException("Budget trop faible : le transport seul coute " + transport + " TND");
        }

        // 2. Repartition par jour : plus proche voisin, 6 h max, budget respecte
        LocalDate dateDepart = req.dateDepart() != null ? req.dateDepart() : LocalDate.now().plusDays(7);
        List<SurpriseResponse.JourSurprise> planning = new ArrayList<>();
        List<Etape> etapes = new ArrayList<>();
        BigDecimal depense = BigDecimal.ZERO;
        LieuDto courant = null;
        int ordre = 1;

        for (int jour = 1; jour <= jours; jour++) {
            int minutes = 0;
            List<String> lieuxDuJour = new ArrayList<>();
            LocalDateTime heure = dateDepart.plusDays(jour - 1).atTime(9, 0);

            while (true) {
                final LieuDto depuis = courant;
                if (depuis == null) {
                    restants.sort(Comparator.comparing(LieuDto::prixOuDefaut));      // 1er lieu : le moins cher
                } else {
                    restants.sort(Comparator.comparingDouble(l -> GeoUtils.distanceKm(depuis, l)));
                }
                LieuDto choisi = null;
                long trajet = 0;
                for (LieuDto l : restants) {
                    long t = depuis == null ? 0 : GeoUtils.minutesTrajet(GeoUtils.distanceKm(depuis, l));
                    boolean tempsOk = minutes + t + l.dureeOuDefaut() <= MINUTES_MAX_PAR_JOUR;
                    boolean budgetOk = depense.add(l.prixOuDefaut()).compareTo(budgetEntrees) <= 0;
                    if (tempsOk && budgetOk) {
                        choisi = l;
                        trajet = t;
                        break;
                    }
                }
                if (choisi == null) break;

                restants.remove(choisi);
                minutes += (int) trajet + choisi.dureeOuDefaut();
                depense = depense.add(choisi.prixOuDefaut());
                lieuxDuJour.add(choisi.getNom());

                Etape e = new Etape();
                e.setNom(choisi.getNom());
                e.setDescription("Jour " + jour + " - " + choisi.categorieNom());
                e.setAdresse(choisi.getAdresse());
                e.setLieuId(choisi.getId());
                e.setOrdre(ordre++);
                LocalDateTime arrivee = heure.plusMinutes(trajet);
                e.setDateArrivee(arrivee);
                e.setDateDepart(arrivee.plusMinutes(choisi.dureeOuDefaut()));
                heure = e.getDateDepart();
                etapes.add(e);
                courant = choisi;
            }
            planning.add(new SurpriseResponse.JourSurprise(jour, lieuxDuJour, minutes));
        }

        if (etapes.isEmpty()) {
            throw new IllegalArgumentException("Budget trop faible pour visiter un lieu dans la region '" + region + "'");
        }

        // 3. Creation du brouillon de voyage
        BigDecimal prixParPersonne = depense.add(transport);
        Voyage voyage = new Voyage();
        voyage.setTitre("Voyage surprise - " + region + " (" + jours + " jour" + (jours > 1 ? "s" : "") + ")");
        voyage.setDescription("Voyage genere automatiquement : " + etapes.size() + " lieux, budget max "
                + req.budgetMax() + " TND par personne.");
        voyage.setDestination(region);
        voyage.setDateDepart(dateDepart.atTime(8, 0));
        voyage.setDateRetour(dateDepart.plusDays(jours - 1L).atTime(20, 0));
        voyage.setNombrePlaces(req.nombrePlaces() != null && req.nombrePlaces() > 0 ? req.nombrePlaces() : 10);
        voyage.setPrix(prixParPersonne);
        voyage.setType("ROADTRIP");
        voyage.creer();                                   // statut = BROUILLON
        voyage.setOrganisateurId(req.organisateurId() != null ? req.organisateurId() : 1L);
        for (Etape e : etapes) {
            e.setVoyage(voyage);
            voyage.getEtapes().add(e);
        }
        Voyage saved = voyageRepository.save(voyage);

        return new SurpriseResponse(saved.getId(), saved.getTitre(), region, jours, req.budgetMax(),
                prixParPersonne, demo, planning);
    }

    private boolean correspond(LieuDto l, String region) {
        String r = region.toLowerCase();
        return (l.getRegion() != null && l.getRegion().toLowerCase().contains(r))
                || (l.getAdresse() != null && l.getAdresse().toLowerCase().contains(r));
    }
}
