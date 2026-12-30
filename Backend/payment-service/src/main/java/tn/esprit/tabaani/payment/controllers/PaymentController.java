package tn.esprit.tabaani.payment.controllers;

import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Objects;
import tn.esprit.tabaani.payment.entities.Payment;
import tn.esprit.tabaani.payment.repositories.PaymentRepository;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/paiements")
@Tag(name = "Paiements", description = "Cautions prélevées suite aux réservations (consultation)")
public class PaymentController {

    public record PaymentResponse(Long id, Long reservationId, String customerSubject, BigDecimal amount,
                                  String status, String failureReason, LocalDateTime processedAt) {
        static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getReservationId(), p.getCustomerSubject(), p.getAmount(),
                    p.getStatus().name(), p.getFailureReason(), p.getProcessedAt());
        }
    }

    private final PaymentRepository repo;

    public PaymentController(PaymentRepository repo) { this.repo = repo; }

    /** Un appelant autre qu'AGENT / ADMIN ne voit que ses propres paiements. */
    private PaymentResponse authorize(PaymentResponse p, Jwt jwt) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean staff = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_AGENT"));
        if (staff || Objects.equals(p.customerSubject(), jwt.getSubject())) return p;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your payment");
    }

    @GetMapping
    @Operation(summary = "Lister les paiements de caution")
    public List<PaymentResponse> list() { return repo.findAll().stream().map(PaymentResponse::from).toList(); }

    @GetMapping("/reservation/{reservationId}")
    @Operation(summary = "Paiement lié à une réservation")
    public PaymentResponse byReservation(@PathVariable Long reservationId, @AuthenticationPrincipal Jwt jwt) {
        PaymentResponse p = repo.findByReservationId(reservationId).map(PaymentResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No payment for reservation " + reservationId));
        return authorize(p, jwt);
    }
}
