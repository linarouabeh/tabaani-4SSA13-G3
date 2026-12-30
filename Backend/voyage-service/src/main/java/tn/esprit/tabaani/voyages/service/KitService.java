package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.client.LieuxClient;
import tn.esprit.tabaani.voyages.client.LocationVoituresClient;
import tn.esprit.tabaani.voyages.client.MarketplaceClient;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;
import tn.esprit.tabaani.voyages.client.dto.MaterielDto;
import tn.esprit.tabaani.voyages.client.dto.VehiculeDto;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.KitResponse;
import tn.esprit.tabaani.voyages.entity.Etape;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.ParticipationRepository;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * F4 - Kit de voyage "cle en main" (Lieux + Marketplace + Location voitures).
 * Analyse le terrain des lieux, construit la liste du materiel et choisit le vehicule.
 */
@Service
@Transactional
public class KitService {

    static final List<String> STATUTS_PARTICIPANTS = List.of("INSCRIT", "CONFIRME");

    private final VoyageRepository voyageRepository;
    private final ParticipationRepository participationRepository;
    private final LieuxClient lieuxClient;
    private final MarketplaceClient marketplaceClient;
    private final LocationVoituresClient locationVoituresClient;

    public KitService(VoyageRepository voyageRepository,
                      ParticipationRepository participationRepository,
                      LieuxClient lieuxClient,
                      MarketplaceClient marketplaceClient,
                      LocationVoituresClient locationVoituresClient) {
        this.voyageRepository = voyageRepository;
        this.participationRepository = participationRepository;
        this.lieuxClient = lieuxClient;
        this.marketplaceClient = marketplaceClient;
        this.locationVoituresClient = locationVoituresClient;
    }

    public KitResponse construireKit(Long voyageId, Integer participants) {
        Voyage voyage = voyageRepository.findById(voyageId)
                .orElseThrow(() -> new ResourceNotFoundException("Voyage introuvable : " + voyageId));
        return construireKit(voyage, nombreParticipants(voyage, participants));
    }

    /** Nombre de participants a utiliser : celui demande, sinon les inscrits/confirmes (au moins 1). */
    public int nombreParticipants(Voyage voyage, Integer demande) {
        if (demande != null && demande > 0) return demande;
        long n = participationRepository.countByVoyageIdAndStatutIn(voyage.getId(), STATUTS_PARTICIPANTS);
        return (int) Math.max(n, 1);
    }

    public static long nombreJours(Voyage voyage) {
        long jours = ChronoUnit.DAYS.between(voyage.getDateDepart().toLocalDate(),
                voyage.getDateRetour().toLocalDate()) + 1;
        return Math.max(jours, 1);
    }

    /** Lieux (microservice Lieux) correspondant aux etapes du voyage. */
    public List<LieuDto> lieuxDuVoyage(Voyage voyage) {
        Map<Long, LieuDto> parId = lieuxClient.getAll().stream()
                .filter(l -> l.getId() != null)
                .collect(Collectors.toMap(LieuDto::getId, Function.identity(), (a, b) -> a));
        List<LieuDto> resultat = new ArrayList<>();
        for (Etape e : voyage.getEtapes()) {
            if (e.getLieuId() != null && parId.containsKey(e.getLieuId())) {
                resultat.add(parId.get(e.getLieuId()));
            }
        }
        return resultat;
    }

    public KitResponse construireKit(Voyage voyage, int participants) {
        List<String> avertissements = new ArrayList<>();
        long jours = nombreJours(voyage);

        // 1. Terrains des lieux de l'itineraire
        List<LieuDto> lieux = lieuxDuVoyage(voyage);
        Set<String> terrains = lieux.stream().map(LieuDto::categorieNom)
                .collect(Collectors.toCollection(TreeSet::new));
        if (lieux.isEmpty()) {
            avertissements.add("Aucune etape liee a un lieu (lieuId) : seul le materiel de base est propose.");
        }

        // 2. Materiel adapte (Marketplace)
        List<MaterielDto> catalogue = marketplaceClient.getMateriels();
        List<KitResponse.LigneMateriel> lignes = new ArrayList<>();
        BigDecimal totalMateriel = BigDecimal.ZERO;
        for (MaterielDto m : catalogue) {
            boolean utile = m.convientPour("TOUS") || terrains.stream().anyMatch(m::convientPour);
            if (!utile) continue;
            int quantite = (int) Math.ceil((double) participants / m.personnesParUniteOuDefaut());
            if (m.getStock() != null && m.getStock() < quantite) {
                avertissements.add("Stock insuffisant pour " + m.getNom() + " (" + m.getStock() + " / " + quantite + ")");
            }
            BigDecimal total = m.prixOuDefaut().multiply(BigDecimal.valueOf(quantite));
            lignes.add(new KitResponse.LigneMateriel(m.getNom(), quantite, m.prixOuDefaut(), total));
            totalMateriel = totalMateriel.add(total);
        }

        // 3. Vehicule adapte au terrain et au groupe (Location voitures)
        String typeRequis;
        if (terrains.contains("DESERT")) typeRequis = "4X4";
        else if (participants > 16) typeRequis = "BUS";
        else if (participants > 4) typeRequis = "MINIBUS";
        else typeRequis = "CITADINE";

        List<VehiculeDto> vehicules = locationVoituresClient.getVehicules();
        List<VehiculeDto> candidats = vehicules.stream()
                .filter(v -> v.typeNormalise().equals(typeRequis) && v.estDisponible())
                .toList();
        if (candidats.isEmpty()) {
            avertissements.add("Aucun vehicule " + typeRequis + " disponible : vehicule de remplacement propose.");
            candidats = vehicules.stream().filter(VehiculeDto::estDisponible).toList();
        }

        KitResponse.VehiculeChoisi choix = null;
        BigDecimal totalVehicules = BigDecimal.ZERO;
        for (VehiculeDto v : candidats) {
            int nombre = (int) Math.ceil((double) participants / v.placesOuDefaut());
            BigDecimal total = v.prixOuDefaut().multiply(BigDecimal.valueOf((long) nombre * jours));
            if (choix == null || total.compareTo(totalVehicules) < 0) {
                choix = new KitResponse.VehiculeChoisi(v.getModele(), v.typeNormalise(), v.placesOuDefaut(),
                        nombre, v.prixOuDefaut(), total, v.estDisponible());
                totalVehicules = total;
            }
        }
        if (choix == null) {
            avertissements.add("Aucun vehicule disponible dans Location voitures.");
        }

        boolean demo = lieux.stream().anyMatch(LieuDto::isDemo)
                || catalogue.stream().anyMatch(MaterielDto::isDemo)
                || vehicules.stream().anyMatch(VehiculeDto::isDemo);

        return new KitResponse(voyage.getId(), participants, jours, terrains, lignes, totalMateriel,
                choix, totalVehicules, demo, avertissements);
    }
}
