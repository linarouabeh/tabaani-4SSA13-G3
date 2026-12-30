package tn.esprit.tabaani.voyages.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.voyages.client.LieuxClient;
import tn.esprit.tabaani.voyages.client.dto.LieuDto;
import tn.esprit.tabaani.voyages.dto.fonctionnalites.ItineraireResponse;
import tn.esprit.tabaani.voyages.entity.Etape;
import tn.esprit.tabaani.voyages.entity.Voyage;
import tn.esprit.tabaani.voyages.exception.ResourceNotFoundException;
import tn.esprit.tabaani.voyages.repository.EtapeRepository;
import tn.esprit.tabaani.voyages.repository.VoyageRepository;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * F1 - Optimiseur d'itineraire (Lieux).
 * Probleme du voyageur de commerce simplifie avec fenetres horaires :
 * heuristique du plus proche voisin qui ne choisit que des lieux encore ouverts
 * a l'arrivee ; sinon on passe au lendemain matin.
 */
@Service
@Transactional
public class ItineraireService {

    private static final LocalTime DEBUT_JOURNEE = LocalTime.of(8, 0);

    private final VoyageRepository voyageRepository;
    private final EtapeRepository etapeRepository;
    private final LieuxClient lieuxClient;

    public ItineraireService(VoyageRepository voyageRepository, EtapeRepository etapeRepository,
                             LieuxClient lieuxClient) {
        this.voyageRepository = voyageRepository;
        this.etapeRepository = etapeRepository;
        this.lieuxClient = lieuxClient;
    }

    public ItineraireResponse optimiser(Long voyageId, boolean appliquer) {
        Voyage voyage = voyageRepository.findById(voyageId)
                .orElseThrow(() -> new ResourceNotFoundException("Voyage introuvable : " + voyageId));
        List<String> avertissements = new ArrayList<>();

        // 1. Recuperer les lieux via OpenFeign
        Map<Long, LieuDto> lieux = lieuxClient.getAll().stream()
                .filter(l -> l.getId() != null)
                .collect(Collectors.toMap(LieuDto::getId, Function.identity(), (a, b) -> a));
        boolean demo = lieux.values().stream().anyMatch(LieuDto::isDemo);

        List<Etape> etapes = new ArrayList<>(voyage.getEtapes());
        etapes.sort(Comparator.comparing(Etape::getOrdre));
        List<Etape> avecLieu = etapes.stream().filter(e -> e.getLieuId() != null && lieux.containsKey(e.getLieuId())).toList();
        List<Etape> sansLieu = etapes.stream().filter(e -> !avecLieu.contains(e)).toList();
        for (Etape e : sansLieu) {
            avertissements.add("Etape '" + e.getNom() + "' sans lieu connu : placee a la fin, non optimisee.");
        }
        if (avecLieu.isEmpty()) {
            avertissements.add("Aucune etape liee a un lieu : rien a optimiser.");
            return new ItineraireResponse(voyageId, 0, 0, 0, false, demo, List.of(), avertissements);
        }

        // Distance de l'ordre actuel
        double distanceAvant = 0;
        for (int i = 1; i < avecLieu.size(); i++) {
            distanceAvant += GeoUtils.distanceKm(lieux.get(avecLieu.get(i - 1).getLieuId()), lieux.get(avecLieu.get(i).getLieuId()));
        }

        // 2. Plus proche voisin avec fenetres horaires (la 1re etape reste le point de depart)
        List<Etape> restantes = new ArrayList<>(avecLieu);
        Etape courante = restantes.remove(0);
        LieuDto lieuCourant = lieux.get(courante.getLieuId());

        LocalDateTime heure = voyage.getDateDepart();
        if (heure.toLocalTime().isBefore(DEBUT_JOURNEE)) heure = heure.toLocalDate().atTime(DEBUT_JOURNEE);

        List<ItineraireResponse.EtapePlanifiee> planning = new ArrayList<>();
        List<Etape> ordreFinal = new ArrayList<>();
        LocalDateTime[] visite = planifier(lieuCourant, heure);
        if (visite == null) {
            heure = heure.toLocalDate().plusDays(1).atTime(DEBUT_JOURNEE);
            visite = planifier(lieuCourant, heure);
        }
        if (visite == null) {
            LocalDateTime debut = heure.toLocalDate().atTime(lieuCourant.ouvertureOuDefaut());
            visite = new LocalDateTime[]{debut, debut.plusMinutes(lieuCourant.dureeOuDefaut())};
        }
        planning.add(planifiee(courante, 1, visite, 0, voyage));
        ordreFinal.add(courante);
        heure = visite[1];
        double distanceApres = 0;

        while (!restantes.isEmpty()) {
            final LieuDto depuis = lieuCourant;
            restantes.sort(Comparator.comparingDouble(e -> GeoUtils.distanceKm(depuis, lieux.get(e.getLieuId()))));

            Etape choisie = null;
            LocalDateTime[] creneau = null;
            for (int essai = 0; essai < 2 && choisie == null; essai++) {
                for (Etape candidate : restantes) {
                    LieuDto lieu = lieux.get(candidate.getLieuId());
                    double km = GeoUtils.distanceKm(depuis, lieu);
                    LocalDateTime arrivee = heure.plusMinutes(GeoUtils.minutesTrajet(km));
                    LocalDateTime[] c = planifier(lieu, arrivee);
                    if (c != null && c[0].toLocalDate().equals(arrivee.toLocalDate())) {
                        choisie = candidate;
                        creneau = c;
                        break;
                    }
                }
                if (choisie == null) {
                    // Plus aucun lieu ouvert aujourd'hui : nuit sur place, reprise le lendemain matin
                    heure = heure.toLocalDate().plusDays(1).atTime(DEBUT_JOURNEE);
                }
            }
            if (choisie == null) {
                // Fenetre impossible (visite plus longue que l'ouverture) : on prend le plus proche quand meme
                choisie = restantes.get(0);
                LieuDto lieu = lieux.get(choisie.getLieuId());
                LocalDateTime debut = heure.toLocalDate().atTime(lieu.ouvertureOuDefaut());
                creneau = new LocalDateTime[]{debut, debut.plusMinutes(lieu.dureeOuDefaut())};
                avertissements.add("'" + choisie.getNom() + "' : duree de visite plus longue que les horaires d'ouverture.");
            }

            LieuDto lieuChoisi = lieux.get(choisie.getLieuId());
            double km = GeoUtils.distanceKm(depuis, lieuChoisi);
            distanceApres += km;
            restantes.remove(choisie);
            planning.add(planifiee(choisie, planning.size() + 1, creneau, km, voyage));
            ordreFinal.add(choisie);
            lieuCourant = lieuChoisi;
            heure = creneau[1];
        }

        planning.stream().filter(ItineraireResponse.EtapePlanifiee::depasseDateRetour).forEach(p ->
                avertissements.add("'" + p.nom() + "' se termine apres la date de retour du voyage."));

        // 3. Appliquer le nouvel ordre si demande
        if (appliquer) {
            int ordre = 1;
            for (int i = 0; i < ordreFinal.size(); i++) {
                Etape e = ordreFinal.get(i);
                e.setOrdre(ordre++);
                e.setDateArrivee(planning.get(i).arrivee());
                e.setDateDepart(planning.get(i).depart());
            }
            for (Etape e : sansLieu) {
                e.setOrdre(ordre++);
            }
            etapeRepository.saveAll(etapes);
        }

        return new ItineraireResponse(voyageId, GeoUtils.arrondi(distanceAvant), GeoUtils.arrondi(distanceApres),
                GeoUtils.arrondi(distanceAvant - distanceApres), appliquer, demo, planning, avertissements);
    }

    /**
     * Creneau de visite a partir d'une heure d'arrivee : on attend l'ouverture si on arrive trop tot.
     * Renvoie null si la visite ne peut pas se terminer avant la fermeture le meme jour.
     */
    private LocalDateTime[] planifier(LieuDto lieu, LocalDateTime arrivee) {
        LocalDateTime ouverture = arrivee.toLocalDate().atTime(lieu.ouvertureOuDefaut());
        LocalDateTime fermeture = arrivee.toLocalDate().atTime(lieu.fermetureOuDefaut());
        LocalDateTime debut = arrivee.isBefore(ouverture) ? ouverture : arrivee;
        LocalDateTime fin = debut.plusMinutes(lieu.dureeOuDefaut());
        if (fin.isAfter(fermeture) || !fin.toLocalDate().equals(debut.toLocalDate())) {
            return null;
        }
        return new LocalDateTime[]{debut, fin};
    }

    private ItineraireResponse.EtapePlanifiee planifiee(Etape e, int ordre, LocalDateTime[] creneau,
                                                        double km, Voyage voyage) {
        LocalDateTime debut = creneau != null ? creneau[0] : null;
        LocalDateTime fin = creneau != null ? creneau[1] : null;
        boolean depasse = fin != null && fin.isAfter(voyage.getDateRetour());
        return new ItineraireResponse.EtapePlanifiee(e.getId(), e.getNom(), e.getLieuId(), ordre,
                debut, fin, GeoUtils.arrondi(km), depasse);
    }
}
