package tn.esprit.tabaani.location.consumer;

import tn.esprit.tabaani.location.config.RabbitConfig;
import tn.esprit.tabaani.location.producer.MessageTokenValidator;
import tn.esprit.tabaani.location.producer.Events;
import org.springframework.messaging.handler.annotation.Header;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.location.services.RentalService;

/** Consumer : applique le résultat de la caution / du remboursement sur la réservation. */
@Component
@ConditionalOnProperty(name = "tabaani.payment.enabled", havingValue = "true")
public class DepositResultListener {

    private static final Logger log = LoggerFactory.getLogger(DepositResultListener.class);
    private final RentalService rentals;
    private final MessageTokenValidator tokens;

    private final org.springframework.amqp.rabbit.core.RabbitTemplate rabbit;

    public DepositResultListener(RentalService rentals, MessageTokenValidator tokens,
                                 org.springframework.amqp.rabbit.core.RabbitTemplate rabbit) {
        this.rabbit = rabbit;
        this.rentals = rentals;
        this.tokens = tokens;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_DEPOSIT_RESULTS)
    public void onResult(Events.DepositResultEvent e, @Header(name = "Authorization", required = false) String token) {
        tokens.check(token);
        log.info("[RabbitMQ] <- deposit result reservation={} status={}", e.reservationId(), e.status());
        rentals.onDepositResult(e.reservationId(), e.succeeded()).ifPresent(c -> rabbit.convertAndSend(
                RabbitConfig.EXCHANGE, RabbitConfig.RK_DEPOSIT_REFUND_REQUESTED,
                new Events.DepositRefundRequestedEvent(c.reservationId(), c.customerSubject(), c.depositAmount()), m -> {
                    if (token != null) m.getMessageProperties().setHeader("Authorization", token);
                    return m;
                }));
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_DEPOSIT_REFUNDED)
    public void onRefunded(Events.DepositRefundedEvent e, @Header(name = "Authorization", required = false) String token) {
        tokens.check(token);
        log.info("[RabbitMQ] <- deposit.refunded reservation={} status={}", e.reservationId(), e.status());
        rentals.onDepositRefunded(e.reservationId());
    }
}
