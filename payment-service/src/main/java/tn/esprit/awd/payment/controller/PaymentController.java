package tn.esprit.awd.payment.controller;

import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.awd.payment.entity.Payment;
import tn.esprit.awd.payment.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/paiements")
@Tag(name = "Paiements", description = "Cautions prélevées suite aux réservations (consultation)")
public class PaymentController {

    public record PaymentResponse(Long id, Long reservationId, Long customerId, BigDecimal amount,
                                  String status, String failureReason, LocalDateTime processedAt) {
        static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getReservationId(), p.getCustomerId(), p.getAmount(),
                    p.getStatus().name(), p.getFailureReason(), p.getProcessedAt());
        }
    }

    private final PaymentRepository repo;

    private final DiscoveryClient discovery;

    public PaymentController(PaymentRepository repo, DiscoveryClient discovery) {
        this.repo = repo;
        this.discovery = discovery;
    }

    private record Me(Long id) {}

    /** Un appelant autre qu'AGENT / ADMIN ne voit que ses propres paiements. */
    private PaymentResponse authorize(PaymentResponse p, Jwt jwt) {
        if (jwt == null) return p; // sécurité désactivée
        java.util.Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
        Object roles = realm == null ? null : realm.get("roles");
        if (roles instanceof java.util.Collection<?> r && (r.contains("ADMIN") || r.contains("AGENT"))) return p;
        var instance = discovery.getInstances("USER-SERVICE").stream().findAny()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "USER-SERVICE unavailable"));
        try {
            Me me = RestClient.create(instance.getUri().toString()).get().uri("/api/utilisateurs/me")
                    .header("Authorization", "Bearer " + jwt.getTokenValue()).retrieve().body(Me.class);
            if (me != null && p.customerId().equals(me.id())) return p;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Identity cannot be verified");
        }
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
