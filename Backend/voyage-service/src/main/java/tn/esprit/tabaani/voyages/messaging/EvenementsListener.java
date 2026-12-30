package tn.esprit.tabaani.voyages.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.voyages.config.RabbitMQConfig;
import tn.esprit.tabaani.voyages.service.ParticipationService;
import tn.esprit.tabaani.voyages.service.SagaAnnulationService;

import java.nio.charset.StandardCharsets;

/** Evenements recus par Voyages (publies par Paiements). */
@Slf4j
@Component
public class EvenementsListener {

    private final ObjectMapper objectMapper;
    private final ParticipationService participationService;
    private final SagaAnnulationService sagaService;

    public EvenementsListener(ObjectMapper objectMapper,
                              ParticipationService participationService,
                              SagaAnnulationService sagaService) {
        this.objectMapper = objectMapper;
        this.participationService = participationService;
        this.sagaService = sagaService;
    }

    /** F5 : le participant promu n'a pas paye a temps -> place au suivant. */
    @RabbitListener(queues = RabbitMQConfig.Q_PAIEMENT_EXPIRE)
    public void onPaiementExpire(Message message) {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("[RabbitMQ] recu paiement.expire : {}", json);
        try {
            Evenements.PaiementExpire e = objectMapper.readValue(json, Evenements.PaiementExpire.class);
            participationService.expirerPaiement(e.voyageId(), e.participationId());
        } catch (Exception ex) {
            // On log sans relancer : sinon RabbitMQ renverrait le message en boucle
            log.error("paiement.expire non traite : {}", ex.getMessage());
        }
    }

    /** F7 : Paiements confirme un remboursement -> suivi de la saga. */
    @RabbitListener(queues = RabbitMQConfig.Q_REMBOURSEMENT_EFFECTUE)
    public void onRemboursementEffectue(Message message) {
        String json = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("[RabbitMQ] recu remboursement.effectue : {}", json);
        try {
            Evenements.RemboursementEffectue e = objectMapper.readValue(json, Evenements.RemboursementEffectue.class);
            sagaService.confirmerRemboursement(e.voyageId(), e.participationId());
        } catch (Exception ex) {
            log.error("remboursement.effectue non traite : {}", ex.getMessage());
        }
    }
}
