package tn.esprit.tabaani.voyages.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // ===== Atelier RabbitMQ (inchange) =====
    @Bean
    public Queue lieuQueue() {
        return new Queue("lieuQueue", true);
    }

    // ===== Exchange commun du projet =====
    public static final String EXCHANGE = "tabaani.events";

    // Routing keys publiees par Voyages
    public static final String RK_PARTICIPATION_PROMUE = "participation.promue";
    public static final String RK_VOYAGE_PRIX_REDUIT   = "voyage.prix-reduit";
    public static final String RK_VOYAGE_ANNULE        = "voyage.annule";
    public static final String RK_VOYAGE_CLOTURE       = "voyage.cloture";

    // Routing keys recues par Voyages (publiees par Paiements)
    public static final String RK_PAIEMENT_EXPIRE         = "paiement.expire";
    public static final String RK_REMBOURSEMENT_EFFECTUE  = "remboursement.effectue";

    // Queues consommees par Voyages
    public static final String Q_PAIEMENT_EXPIRE        = "voyages.paiement-expire";
    public static final String Q_REMBOURSEMENT_EFFECTUE = "voyages.remboursement-effectue";

    // Queues de demonstration : ce que Paiements et Covoiturage recevront
    // (a supprimer quand ces microservices declareront leurs propres queues)
    public static final String Q_DEMO_PAIEMENTS   = "paiements.demo";
    public static final String Q_DEMO_COVOITURAGE = "covoiturage.demo";

    @Bean
    public TopicExchange tabaaniExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue paiementExpireQueue() {
        return new Queue(Q_PAIEMENT_EXPIRE, true);
    }

    @Bean
    public Queue remboursementEffectueQueue() {
        return new Queue(Q_REMBOURSEMENT_EFFECTUE, true);
    }

    @Bean
    public Queue paiementsDemoQueue() {
        return new Queue(Q_DEMO_PAIEMENTS, true);
    }

    @Bean
    public Queue covoiturageDemoQueue() {
        return new Queue(Q_DEMO_COVOITURAGE, true);
    }

    @Bean
    public Binding bindPaiementExpire() {
        return BindingBuilder.bind(paiementExpireQueue()).to(tabaaniExchange()).with(RK_PAIEMENT_EXPIRE);
    }

    @Bean
    public Binding bindRemboursementEffectue() {
        return BindingBuilder.bind(remboursementEffectueQueue()).to(tabaaniExchange()).with(RK_REMBOURSEMENT_EFFECTUE);
    }

    // Paiements recoit : participation.promue, voyage.prix-reduit, voyage.annule
    @Bean
    public Binding bindDemoPaiementsPromue() {
        return BindingBuilder.bind(paiementsDemoQueue()).to(tabaaniExchange()).with(RK_PARTICIPATION_PROMUE);
    }

    @Bean
    public Binding bindDemoPaiementsPrix() {
        return BindingBuilder.bind(paiementsDemoQueue()).to(tabaaniExchange()).with(RK_VOYAGE_PRIX_REDUIT);
    }

    @Bean
    public Binding bindDemoPaiementsAnnule() {
        return BindingBuilder.bind(paiementsDemoQueue()).to(tabaaniExchange()).with(RK_VOYAGE_ANNULE);
    }

    // Covoiturage recoit : voyage.annule
    @Bean
    public Binding bindDemoCovoiturageAnnule() {
        return BindingBuilder.bind(covoiturageDemoQueue()).to(tabaaniExchange()).with(RK_VOYAGE_ANNULE);
    }
}
