package tn.esprit.marketplace.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.client.PlaceDto;
import tn.esprit.marketplace.client.TripDto;
import tn.esprit.marketplace.client.UserDto;
import tn.esprit.marketplace.entity.GearItem;
import tn.esprit.marketplace.repository.*;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class GearService {
    private final GearItemRepository gearRepo;
    private final GearCategoryRepository categoryRepo;
    private final GearReviewRepository reviewRepo;
    private final PartnerServices partners;

    public GearService(GearItemRepository gearRepo, GearCategoryRepository categoryRepo,
                       GearReviewRepository reviewRepo, PartnerServices partners) {
        this.gearRepo = gearRepo;
        this.categoryRepo = categoryRepo;
        this.reviewRepo = reviewRepo;
        this.partners = partners;
    }

    // SYNC 1 (Utilisateurs) : publier une annonce
    // Règles : propriétaire existant, non banni, compte étudiant vérifié ; caution par défaut = 3 jours de location
    public GearItem create(GearItem g) {
        if (g.getOwnerId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownerId obligatoire");
        if (g.getPricePerDay() == null || g.getPricePerDay().signum() <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prix/jour invalide");

        UserDto owner = partners.activeUser(g.getOwnerId());
        if (Boolean.FALSE.equals(owner.studentVerified()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte étudiant non vérifié : publication refusée");

        if (g.getCategory() == null || g.getCategory().getId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Catégorie obligatoire");
        g.setCategory(categoryRepo.findById(g.getCategory().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Catégorie introuvable")));

        if (g.getDepositAmount() == null) {
            g.setDepositAmount(g.getPricePerDay().multiply(BigDecimal.valueOf(3)));
        }
        g.setId(null);
        return gearRepo.save(g);
    }

    // Détails : matériel + propriétaire (Utilisateurs) + note moyenne ; si Utilisateurs est en panne, owner = null
    public Map<String, Object> details(Long id) {
        GearItem g = gearRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matériel introuvable"));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("gear", g);
        try {
            res.put("owner", partners.user(g.getOwnerId()));
        } catch (ResponseStatusException e) {
            res.put("owner", null);
        }
        Double avg = reviewRepo.averageRating(id);
        res.put("averageRating", avg == null ? 0.0 : Math.round(avg * 10) / 10.0);
        res.put("reviewCount", reviewRepo.countByGearId(id));
        return res;
    }

    public record Recommendation(GearItem gear, double averageRating, BigDecimal estimatedCost, String matchedKeyword) {}

    // SYNC 4 (Voyages + Lieux + Utilisateurs) : matériel conseillé pour un voyage
    // Voyage -> dates + lieu ; Lieu -> catégorie ; on garde le matériel libre sur les dates du voyage
    public List<Recommendation> recommend(Long tripId, Long userId) {
        partners.activeUser(userId);
        TripDto trip = partners.trip(tripId);
        if (trip.startDate() == null || trip.endDate() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le voyage n'a pas de dates");
        PlaceDto place = partners.place(trip.placeId());

        long days = ChronoUnit.DAYS.between(trip.startDate(), trip.endDate()) + 1;
        Set<Long> seen = new HashSet<>();
        List<Recommendation> result = new ArrayList<>();
        for (String kw : keywordsFor(place.category())) {
            for (GearItem g : gearRepo.recommend(userId, kw, trip.startDate(), trip.endDate())) {
                if (!seen.add(g.getId())) continue;
                Double avg = reviewRepo.averageRating(g.getId());
                result.add(new Recommendation(g, avg == null ? 0.0 : Math.round(avg * 10) / 10.0,
                        g.getPricePerDay().multiply(BigDecimal.valueOf(days)), kw));
            }
        }
        result.sort(Comparator.comparingDouble(Recommendation::averageRating).reversed()
                .thenComparing(r -> r.gear().getPricePerDay()));
        return result;
    }

    // À adapter aux vraies catégories du service Lieux (place_categories) et à tes gear_categories
    private List<String> keywordsFor(String placeCategory) {
        String c = placeCategory == null ? "" : placeCategory.toLowerCase();
        if (c.contains("rando") || c.contains("montagne") || c.contains("forêt") || c.contains("foret") || c.contains("hik"))
            return List.of("randonn", "tente", "sac", "camping");
        if (c.contains("plage") || c.contains("mer") || c.contains("beach"))
            return List.of("plage", "nautique", "snorkel");
        if (c.contains("désert") || c.contains("desert"))
            return List.of("désert", "tente", "camping");
        if (c.contains("culture") || c.contains("histor") || c.contains("musée") || c.contains("musee"))
            return List.of("photo", "audio");
        return List.of("camping");
    }
}
