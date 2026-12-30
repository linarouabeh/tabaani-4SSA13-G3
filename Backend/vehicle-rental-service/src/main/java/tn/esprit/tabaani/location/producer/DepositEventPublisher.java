package tn.esprit.tabaani.location.producer;

import tn.esprit.tabaani.location.config.RabbitConfig;
import org.springframework.amqp.core.Message;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producer async : publie les événements métier APRÈS le commit transactionnel.
 * 1) deposit.requested — création réservation
 * 2) deposit.refund.requested — annulation CONFIRMEE
 * 3) rental.completed — check-out
 */
@Component
@ConditionalOnProperty(name = "tabaani.payment.enabled", havingValue = "true")
public class DepositEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DepositEventPublisher.class);
    private final RabbitTemplate rabbit;

    public DepositEventPublisher(RabbitTemplate rabbit) { this.rabbit = rabbit; }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationRequested(ReservationRequestedEvent e) {
        Events.DepositRequestedEvent msg = new Events.DepositRequestedEvent(e.reservationId(), e.customerSubject(), e.depositAmount());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_DEPOSIT_REQUESTED, msg, this::addToken);
        log.info("[RabbitMQ] -> {} reservation={}", RabbitConfig.RK_DEPOSIT_REQUESTED, e.reservationId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationCancelled(ReservationCancelledEvent e) {
        Events.DepositRefundRequestedEvent msg =
                new Events.DepositRefundRequestedEvent(e.reservationId(), e.customerSubject(), e.depositAmount());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_DEPOSIT_REFUND_REQUESTED, msg, this::addToken);
        log.info("[RabbitMQ] -> {} reservation={}", RabbitConfig.RK_DEPOSIT_REFUND_REQUESTED, e.reservationId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRentalCompleted(RentalCompletedLocalEvent e) {
        Events.RentalCompletedEvent msg = new Events.RentalCompletedEvent(
                e.reservationId(), e.vehicleId(), e.customerSubject(), e.inspectionResult(), e.hasDamage());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_RENTAL_COMPLETED, msg, this::addToken);
        log.info("[RabbitMQ] -> {} reservation={}", RabbitConfig.RK_RENTAL_COMPLETED, e.reservationId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEvent(DomainEvent e) {
        var body = new java.util.HashMap<String, Object>();
        body.put("reservationId", e.reservationId());
        body.put("customerSubject", e.customerSubject());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, e.routingKey(),
                body);
        log.info("[RabbitMQ] -> {} reservation={}", e.routingKey(), e.reservationId());
    }

    /** Ajoute le jeton en en-tête du message (AFTER_COMMIT s'exécute sur le thread de la requête). */
    private Message addToken(Message message) {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth) {
            message.getMessageProperties().setHeader("Authorization", auth.getToken().getTokenValue());
        }
        message.getMessageProperties().setCorrelationId(java.util.UUID.randomUUID().toString());
        return message;
    }
}
