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
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.LocalDateTime;

/**
 * Consumer de "deposit.refund.requested" puis Producer de "deposit.refunded".
 * Idempotent : un paiement déjà REFUNDED n'est pas retraité.
 */
@Component
public class DepositRefundListener {

    private static final Logger log = LoggerFactory.getLogger(DepositRefundListener.class);

    @Autowired
    private MessageTokenValidator tokens;

    private final PaymentRepository payments;
    private final RabbitTemplate rabbit;

    public DepositRefundListener(PaymentRepository payments, RabbitTemplate rabbit) {
        this.payments = payments;
        this.rabbit = rabbit;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_DEPOSIT_REFUNDS)
    public void onRefundRequested(Events.DepositRefundRequestedEvent e,
            @Header(name = "Authorization", required = false) String token,
            @Header(name = "amqp_correlationId", required = false) String correlationId) {
        tokens.check(token);
        log.info("[RabbitMQ] <- deposit.refund.requested reservation={}", e.reservationId());

        Payment p = payments.findByReservationId(e.reservationId()).orElse(null);
        if (p == null) {
            log.warn("No payment to refund for reservation {}", e.reservationId());
            return;
        }
        if (p.getStatus() == PaymentStatus.REFUNDED) {
            log.info("Payment already refunded for reservation {}", e.reservationId());
        } else if (p.getStatus() == PaymentStatus.SUCCEEDED) {
            p.setStatus(PaymentStatus.REFUNDED);
            p.setProcessedAt(LocalDateTime.now());
            payments.save(p);
        } else {
            log.warn("Cannot refund payment status={} for reservation {}", p.getStatus(), e.reservationId());
            return;
        }

        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_DEPOSIT_REFUNDED,
                new Events.DepositRefundedEvent(e.reservationId(), PaymentStatus.REFUNDED.name()), m -> {
            if (token != null) m.getMessageProperties().setHeader("Authorization", token);
            m.getMessageProperties().setCorrelationId(correlationId);
            return m;
        });
        log.info("[RabbitMQ] -> {} reservation={}", RabbitConfig.RK_DEPOSIT_REFUNDED, e.reservationId());
    }
}
