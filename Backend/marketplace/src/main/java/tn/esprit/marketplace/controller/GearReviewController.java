package tn.esprit.marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.entity.*;
import tn.esprit.marketplace.repository.*;
import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class GearReviewController {
    private final GearReviewRepository repo;
    private final GearItemRepository gears;
    private final GearReservationRepository reservations;

    public GearReviewController(GearReviewRepository repo, GearItemRepository gears,
                                GearReservationRepository reservations) {
        this.repo = repo;
        this.gears = gears;
        this.reservations = reservations;
    }

    @GetMapping
    public List<GearReview> all() { return repo.findAll(); }

    @GetMapping("/{id}")
    public GearReview get(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Avis introuvable"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GearReview create(@RequestBody GearReview r) {
        checkRating(r.getRating());
        if (r.getReviewerId() == null || r.getGear() == null || r.getGear().getId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reviewerId et gear.id obligatoires");
        GearItem gear = gears.findById(r.getGear().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matériel introuvable"));
        if (!reservations.existsByGear_IdAndRenterIdAndStatus(gear.getId(), r.getReviewerId(), "RETURNED"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Avis réservé à un locataire qui a rendu ce matériel");
        if (repo.existsByGear_IdAndReviewerId(gear.getId(), r.getReviewerId()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Avis déjà publié");
        r.setId(null);
        r.setGear(gear);
        return repo.save(r);
    }

    @PutMapping("/{id}")
    public GearReview update(@PathVariable Long id, @RequestBody GearReview r) {
        checkRating(r.getRating());
        GearReview old = get(id);
        old.setRating(r.getRating());
        old.setComment(r.getComment());
        return repo.save(old);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { repo.delete(get(id)); }

    private void checkRating(Integer n) {
        if (n == null || n < 1 || n > 5)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rating entre 1 et 5");
    }
}
