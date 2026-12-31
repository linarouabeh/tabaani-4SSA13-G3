package tn.esprit.marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.entity.*;
import tn.esprit.marketplace.repository.*;
import java.util.List;

@RestController
@RequestMapping("/api/availabilities")
public class GearAvailabilityController {
    private final GearAvailabilityRepository repo;
    private final GearItemRepository gears;

    public GearAvailabilityController(GearAvailabilityRepository repo, GearItemRepository gears) {
        this.repo = repo;
        this.gears = gears;
    }

    @GetMapping
    public List<GearAvailability> all() { return repo.findAll(); }

    @GetMapping("/{id}")
    public GearAvailability get(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Période introuvable"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GearAvailability create(@RequestBody GearAvailability a) {
        a.setId(null);
        return save(a);
    }

    @PutMapping("/{id}")
    public GearAvailability update(@PathVariable Long id, @RequestBody GearAvailability a) {
        get(id);
        a.setId(id);
        return save(a);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { repo.delete(get(id)); }

    private GearAvailability save(GearAvailability a) {
        if (a.getStartDate() == null || a.getEndDate() == null || a.getEndDate().isBefore(a.getStartDate())
                || a.getGear() == null || a.getGear().getId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "gear.id et dates valides obligatoires");
        a.setGear(gears.findById(a.getGear().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matériel introuvable")));
        if (a.getAvailable() == null) a.setAvailable(false);
        return repo.save(a);
    }
}
