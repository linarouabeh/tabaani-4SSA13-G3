package tn.esprit.marketplace.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.marketplace.entity.GearReservation;
import tn.esprit.marketplace.repository.GearReservationRepository;
import tn.esprit.marketplace.service.ReservationService;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationService service;
    private final GearReservationRepository repo;
    private final tn.esprit.marketplace.service.ReservationCore core;

    public ReservationController(ReservationService service, GearReservationRepository repo,
                                 tn.esprit.marketplace.service.ReservationCore core) {
        this.core = core;
        this.service = service;
        this.repo = repo;
    }

    // SYNC 3 : POST /api/reservations
    @PostMapping
    public ResponseEntity<GearReservation> create(@RequestBody ReservationService.ReservationRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @PutMapping("/{id}")
    public GearReservation update(@PathVariable Long id, @RequestBody ReservationService.ReservationRequest req) {
        return service.update(id, req);
    }

    // 1er DELETE : annule (garde l'historique). DELETE d'une réservation déjà annulée : suppression réelle
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        GearReservation r = repo.findById(id).orElse(null);
        if (r == null) return ResponseEntity.notFound().build();
        if ("CANCELLED".equals(r.getStatus())) {
            repo.delete(r);
            return ResponseEntity.noContent().build();
        }
        if ("RETURNED".equals(r.getStatus()))
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Réservation terminée : conservée"));
        return ResponseEntity.ok(core.cancel(id, "CANCELLED_BY_USER").orElseThrow());
    }

    // SYNC 2 : POST /api/reservations/{id}/return
    @PostMapping("/{id}/return")
    public Map<String, Object> returnGear(@PathVariable Long id,
                                          @RequestBody(required = false) ReservationService.ReturnRequest req) {
        return service.returnGear(id, req);
    }

    // GET /api/reservations  ou  GET /api/reservations?renterId=2
    @GetMapping
    public List<GearReservation> all(@RequestParam(required = false) Long renterId) {
        return renterId == null ? repo.findAll() : repo.findByRenterIdOrderByCreatedAtDesc(renterId);
    }

    @GetMapping("/{id}")
    public ResponseEntity<GearReservation> get(@PathVariable Long id) {
        return repo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }
}
