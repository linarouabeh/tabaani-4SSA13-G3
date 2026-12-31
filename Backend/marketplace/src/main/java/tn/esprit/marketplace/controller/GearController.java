package tn.esprit.marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.marketplace.entity.GearItem;
import tn.esprit.marketplace.repository.GearItemRepository;
import tn.esprit.marketplace.service.GearService;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/gears")
public class GearController {

    private final GearItemRepository repo;
    private final GearService service;

    public GearController(GearItemRepository repo, GearService service) {
        this.repo = repo;
        this.service = service;
    }

    // Lister et rechercher : GET /api/gears  ou  GET /api/gears?keyword=tente
    @GetMapping
    public List<GearItem> list(@RequestParam(required = false) String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return repo.findAll();
        }
        return repo.findByNameContainingIgnoreCase(keyword);
    }

    // SYNC 2 : GET /api/gears/{id}/details
    @GetMapping("/{id}/details")
    public Map<String, Object> details(@PathVariable Long id) {
        return service.details(id);
    }

    // SYNC 4 : GET /api/gears/recommendations?tripId=1&userId=2
    @GetMapping("/recommendations")
    public List<GearService.Recommendation> recommendations(@RequestParam Long tripId, @RequestParam Long userId) {
        return service.recommend(tripId, userId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<GearItem> getById(@PathVariable Long id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // SYNC 1
    @PostMapping
    public ResponseEntity<GearItem> create(@RequestBody GearItem g) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(g));
    }

    @PutMapping("/{id}")
    public ResponseEntity<GearItem> update(@PathVariable Long id, @RequestBody GearItem g) {
        return repo.findById(id).map(old -> {
            old.setName(g.getName());
            old.setDescription(g.getDescription());
            old.setPricePerDay(g.getPricePerDay());
            old.setDepositAmount(g.getDepositAmount());
            old.setStatus(g.getStatus());
            if (g.getCategory() != null) old.setCategory(g.getCategory());
            return ResponseEntity.ok(repo.save(old));
        }).orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('admin')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!repo.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        repo.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
