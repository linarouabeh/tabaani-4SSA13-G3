package tn.esprit.awd.vehiclerental.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Client Feign vers PAYMENT-SERVICE (caution liée à une réservation). */
@FeignClient(name = "PAYMENT-SERVICE")
public interface PaymentClient {

    @GetMapping("/api/paiements/reservation/{reservationId}")
    PaymentDto byReservation(@PathVariable("reservationId") Long reservationId);

    record PaymentDto(Long id, Long reservationId, Long customerId, BigDecimal amount,
                      String status, String failureReason, LocalDateTime processedAt) {}
}
