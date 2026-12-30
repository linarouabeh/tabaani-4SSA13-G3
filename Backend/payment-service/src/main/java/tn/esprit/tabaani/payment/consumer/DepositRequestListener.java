package tn.esprit.tabaani.payment.consumer;

import tn.esprit.tabaani.payment.repositories.PaymentRepository;
import tn.esprit.tabaani.payment.producer.Events;
import tn.esprit.tabaani.payment.producer.MessageTokenValidator;
import tn.esprit.tabaani.payment.config.RabbitConfig;
import tn.esprit.tabaani.payment.entities.Payment;
import tn.esprit.tabaani.payment.entities.PaymentStatus;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;

/**
 * Consumer de "deposit.requested" puis Producer de "deposit.succeeded" / "deposit.failed" (saga de la caution).
 * Paiement simulé : refusé si le montant dépasse payment.max-deposit. Idempotent (un paiement par réservation).
 */
@Component
public class DepositRequestListener {

    private static final Logger log = LoggerFactory.getLogger(DepositRequestListener.class);

    @Autowired
    private MessageTokenValidator tokens;

    private final PaymentRepository payments;
    private final RabbitTemplate rabbit;
    private final BigDecimal maxDeposit;

    public DepositRequestListener(PaymentRepository payments, RabbitTemplate rabbit,
                                  @Value("${payment.max-deposit:2000}") BigDecimal maxDeposit) {
        this.payments = payments;
        this.rabbit = rabbit;
        this.maxDeposit = maxDeposit;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_DEPOSIT_REQUESTS)
    public void onDepositRequested(Events.DepositRequestedEvent e,
            @Header(name = "Authorization", required = false) String token,
            @Header(name = "amqp_correlationId", required = false) String correlationId) {
        tokens.check(token);
        log.info("[RabbitMQ] <- deposit.requested reservation={} amount={}", e.reservationId(), e.amount());

        Payment p = payments.findByReservationId(e.reservationId()).orElseGet(() -> {
            Payment n = new Payment();
            n.setReservationId(e.reservationId());
            n.setCustomerSubject(e.customerSubject());
            n.setAmount(e.amount());
            boolean accepted = e.amount() == null || e.amount().compareTo(maxDeposit) <= 0;
            n.setStatus(accepted ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED);
            if (!accepted) n.setFailureReason("Deposit exceeds the limit of " + maxDeposit);
            return payments.save(n);
        });

        boolean ok = p.getStatus() == PaymentStatus.SUCCEEDED;
        String routingKey = ok ? RabbitConfig.RK_DEPOSIT_SUCCEEDED : RabbitConfig.RK_DEPOSIT_FAILED;
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, routingKey,
                new Events.DepositResultEvent(p.getReservationId(), p.getStatus().name(), p.getFailureReason()), m -> {
            if (token != null) m.getMessageProperties().setHeader("Authorization", token);
            m.getMessageProperties().setCorrelationId(correlationId);
            return m;
        });
        log.info("[RabbitMQ] -> {} reservation={}", routingKey, p.getReservationId());
    }
}
