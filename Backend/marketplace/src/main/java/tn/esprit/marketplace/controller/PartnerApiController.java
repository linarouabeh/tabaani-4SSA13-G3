package tn.esprit.marketplace.controller;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.marketplace.repository.GearItemRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Contrats attendus par les microservices Voyages et Lieux. */
@RestController
@RequestMapping("/api")
public class PartnerApiController {
    private final GearItemRepository gears;

    public PartnerApiController(GearItemRepository gears) {
        this.gears = gears;
    }

    public record Materiel(Long id, String nom, String terrain, BigDecimal prix,
                           int stock, int personnesParUnite, boolean demo) {}

    public record Disponible(Long id, String name, BigDecimal pricePerDay, BigDecimal depositAmount) {}

    @Operation(summary = "Catalogue pour le kit de voyage (service Voyages)")
    @GetMapping("/materiels")
    public List<Materiel> materiels() {
        return gears.findByStatus("AVAILABLE").stream()
                .map(g -> new Materiel(g.getId(), g.getName(), "TOUS", g.getPricePerDay(), 1, 1, false))
                .toList();
    }

    @Operation(summary = "Materiel libre sur une periode (service Lieux)")
    @GetMapping("/gears/availability")
    public List<Disponible> availability(@RequestParam String keyword,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de fin precede la date de debut");
        }
        return gears.findAvailable(keyword, from, to).stream()
                .map(g -> new Disponible(g.getId(), g.getName(), g.getPricePerDay(), g.getDepositAmount()))
                .toList();
    }
}
