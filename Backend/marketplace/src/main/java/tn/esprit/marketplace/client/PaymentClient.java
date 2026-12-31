package tn.esprit.marketplace.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import java.math.BigDecimal;

@FeignClient(name = "${clients.payments.name:PAYMENT-SERVICE}", url = "${clients.payments.url:}")
public interface PaymentClient {

    // Bloque le paiement (location + caution). referenceType permet à Paiements de renvoyer le bon événement.
    @PostMapping("/api/payments/hold")
    PaymentDto hold(@RequestBody HoldRequest request);

    // Règle la caution : refundAmount rendu au locataire, captureAmount gardé pour le propriétaire
    @PostMapping("/api/payments/{paymentId}/deposit")
    PaymentDto settleDeposit(@PathVariable("paymentId") Long paymentId, @RequestBody DepositSettlement settlement);

    record HoldRequest(Long userId, String referenceType, Long referenceId, BigDecimal amount, String description) {}

    record DepositSettlement(BigDecimal refundAmount, BigDecimal captureAmount, String reason) {}
}
