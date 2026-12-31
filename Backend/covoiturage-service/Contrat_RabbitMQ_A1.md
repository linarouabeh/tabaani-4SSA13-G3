# Tabaani · Contrat RabbitMQ A1 · Version 1

**Émetteur** `covoiturage-service` → **Consommateur prévu** `lieux-decouverte-service` (Ibtissem)

## 1. Paramètres de consommation

| Paramètre | Valeur |
|---|---|
| Queue | `trajet.evenements.v1` (constante `EVENEMENTS`), durable |
| Exchange | `""` (chaîne vide, exchange par défaut de RabbitMQ) |
| Routing key | `trajet.evenements.v1` |
| Corps AMQP | Un objet JSON par message, directement à la racine, encodé en UTF-8 |
| Content type | `application/json` |
| Delivery mode | `PERSISTENT` |
| Sérialisation | `tools.jackson.databind.ObjectMapper.writeValueAsString` puis `getBytes(StandardCharsets.UTF_8)` |
| Publication | `rabbit.send("", EVENEMENTS, message, correlation)` |

Écouter **trajet.evenements.v1**. Les cinq événements partagent la même routing key. Le champ JSON `eventType` permet de les distinguer. La configuration ne déclare aucun exchange personnalisé. La classe historique `TrajetProducer` publie séparément du texte sur `trajetQueue`.

## 2. Exemple complet de TRAJET_CREE

Exemple illustratif conforme à `TrajetEvent.creer`, avec les villes, le prix et le nombre de places du scénario de création de `OffresTests`. Les identifiants et horodatages illustrent une exécution possible. Ce message ne provient pas d’une capture du broker.

```json
{
  "eventId": "f30b8744-3513-4ba5-a84a-8d5e2b642ed9",
  "eventType": "TRAJET_CREE",
  "trajetId": 10,
  "depart": "Tunis",
  "destination": "Tabarka",
  "dateDepart": "2026-12-25T09:00:00",
  "dateArriveeEstimee": "2026-12-25T12:00:00",
  "placesDisponibles": 1,
  "prixParPlace": 10.00,
  "statut": "PROGRAMME",
  "offreDisponible": true,
  "motifIndisponibilite": null,
  "dateEvenement": "2026-12-24T08:15:30.123Z",
  "versionContrat": 1,
  "version": 42
}
```

## 3. Types d’événements

Les cinq valeurs de `TrajetEvent.Type` utilisent les **mêmes 15 champs**. Chaque message contient l’état du trajet au moment de l’écriture dans l’outbox.

| Valeur exacte | Déclencheur |
|---|---|
| `TRAJET_CREE` | Création du trajet dans `TrajetServiceImpl`. |
| `TRAJET_MODIFIE` | Modification effective des données de transport, hors passage à ANNULE. La comparaison inclut le conducteur, les villes, les horaires, les places, le prix et le statut. |
| `DISPONIBILITE_MODIFIEE` | Prise ou libération d’une place dans `ReservationTrajetServiceImpl`. Une réservation en attente sans changement de place ne produit aucun événement de disponibilité. |
| `TRAJET_ANNULE` | Passage d’un autre statut à `ANNULE` lors de la modification. |
| `TRAJET_SUPPRIME` | Suppression du trajet. Le motif vaut `SUPPRIME` et le statut conserve la valeur du trajet. |

## 4. Schéma commun

`@JsonInclude(JsonInclude.Include.ALWAYS)` conserve les champs dont la valeur est `null`.

| Champ JSON | Type Java | Format et signification |
|---|---|---|
| `eventId` | `UUID` | Chaîne UUID générée par `UUID.randomUUID()`, avec tirets. |
| `eventType` | `TrajetEvent.Type` | Chaîne, une des cinq valeurs ci-dessus. |
| `trajetId` | `Long` | Nombre entier, identifiant du trajet. |
| `depart` | `String` | Chaîne, ville de départ. |
| `destination` | `String` | Chaîne, ville de destination. |
| `dateDepart` | `LocalDateTime` | Chaîne ISO 8601 locale, sans fuseau ni décalage UTC. |
| `dateArriveeEstimee` | `LocalDateTime` | Même format local ou `null` si inconnue. |
| `placesDisponibles` | `Integer` | Nombre entier de places restantes. |
| `prixParPlace` | `BigDecimal` | Nombre JSON décimal, sans guillemets. La colonne JPA a une précision de 10 et une échelle de 2. Le nombre de zéros finaux du JSON peut varier. |
| `statut` | `StatutTrajet` | Chaîne parmi `PROGRAMME`, `COMPLET`, `ANNULE`, `TERMINE`. |
| `offreDisponible` | `boolean` | Booléen JSON, vrai exactement lorsque le motif est nul. |
| `motifIndisponibilite` | `String` | Chaîne selon les règles ci-dessous ou `null`. |
| `dateEvenement` | `Instant` | Chaîne ISO 8601 en UTC avec suffixe `Z`, générée par `Instant.now()`. |
| `versionContrat` | `int` | Entier constant `1`. |
| `version` | `long` | Entier, identifiant global de la ligne d’outbox. Les versions d’un trajet peuvent avoir des intervalles. |

Les dates peuvent inclure des fractions de seconde. Le DTO ne fixe aucun fuseau pour les deux horaires locaux.

### Calcul de la disponibilité

La première condition satisfaite dans `TrajetEvent.motif` détermine le résultat.

| Priorité | Condition | motifIndisponibilite |
|---|---|---|
| 1 | Événement `TRAJET_SUPPRIME` | `SUPPRIME` |
| 2 | Statut différent de `PROGRAMME` | Nom du statut, soit `COMPLET`, `ANNULE` ou `TERMINE` |
| 3 | Places disponibles ≤ 0 | `COMPLET` |
| 4 | Départ antérieur ou égal à l’heure locale du calcul | `DEPART_PASSE` |
| 5 | Arrivée estimée absente | `ARRIVEE_INCONNUE` |
| 6 | Aucune condition précédente | `null` |

Ainsi, même un événement `TRAJET_CREE` peut avoir `offreDisponible=false`.

## 5. Publication et reprises

`JournalTrajet` enregistre le JSON dans la transaction métier. Le relais lit jusqu’à 50 lignes par ordre croissant d’identifiant. Par défaut, il attend 3 000 ms entre la fin d’une exécution et le début de la suivante. La configuration active les confirmations corrélées, les retours et le mode mandatory.

Le relais attend jusqu’à 5 secondes par confirmation. Il supprime la ligne après confirmation positive du broker sans retour de message. Cette confirmation concerne le broker. Le traitement par le consommateur est distinct.

En cas de refus, de retour ou d’erreur, le relais interrompt le lot et peut republier le même JSON. **Prévoir les doublons côté consommateur** en reconnaissant le même `eventId`. Pour une vue de l’état courant, comparer la `version` reçue à la dernière version traitée pour ce `trajetId`, y compris après suppression.

## 6. Sources Java intégrales

Chemin commun dans `covoiturage-service` · `src/main/java/tn/esprit/tabaani/covoiturageservice/`

### dto/TrajetEvent.java

```java
package tn.esprit.tabaani.covoiturageservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.esprit.tabaani.covoiturageservice.entities.StatutTrajet;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record TrajetEvent(UUID eventId, Type eventType, Long trajetId,
                          String depart, String destination, LocalDateTime dateDepart,
                          LocalDateTime dateArriveeEstimee, Integer placesDisponibles,
                          BigDecimal prixParPlace, StatutTrajet statut, boolean offreDisponible,
                          String motifIndisponibilite, Instant dateEvenement,
                          int versionContrat, long version) {

    public enum Type {
        TRAJET_CREE, TRAJET_MODIFIE, DISPONIBILITE_MODIFIEE, TRAJET_ANNULE, TRAJET_SUPPRIME
    }

    public static TrajetEvent creer(Trajet t, Type type, long version) {
        String motif = motif(t, type);
        return new TrajetEvent(UUID.randomUUID(), type, t.getId(), t.getDepart(), t.getDestination(),
                t.getDateDepart(), t.getDateArriveeEstimee(), t.getPlacesDisponibles(),
                t.getPrixParPlace(), t.getStatut(), motif == null, motif, Instant.now(), 1, version);
    }

    private static String motif(Trajet t, Type type) {
        if (type == Type.TRAJET_SUPPRIME) return "SUPPRIME";
        if (t.getStatut() != StatutTrajet.PROGRAMME) return t.getStatut().name();
        if (t.getPlacesDisponibles() <= 0) return "COMPLET";
        if (!t.getDateDepart().isAfter(LocalDateTime.now())) return "DEPART_PASSE";
        if (t.getDateArriveeEstimee() == null) return "ARRIVEE_INCONNUE";
        return null;
    }
}

```

### producer/RelaisTrajet.java

```java
package tn.esprit.tabaani.covoiturageservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetOutboxRepository;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static tn.esprit.tabaani.covoiturageservice.config.RabbitMQConfig.EVENEMENTS;

@Component
@ConditionalOnProperty(name = "tabaani.outbox.active", matchIfMissing = true)
public class RelaisTrajet {

    private static final Logger log = LoggerFactory.getLogger(RelaisTrajet.class);
    private final TrajetOutboxRepository repository;
    private final RabbitTemplate rabbit;

    public RelaisTrajet(TrajetOutboxRepository repository, RabbitTemplate rabbit) {
        this.repository = repository;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${tabaani.outbox.delai-ms:3000}")
    public void publier() {
        for (var ligne : repository.findTop50ByOrderByIdAsc()) {
            var message = MessageBuilder.withBody(ligne.getPayload().getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
            var correlation = new CorrelationData();
            try {
                rabbit.send("", EVENEMENTS, message, correlation);
                var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirmation.ack() || correlation.getReturned() != null) {
                    log.warn("Publication refusée ou non routée, version {} conservée", ligne.getId());
                    return;
                }
                repository.deleteById(ligne.getId());
                log.info("Publication confirmée par RabbitMQ vers {}, version {}", EVENEMENTS, ligne.getId());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception ex) {
                log.warn("Nouvelle tentative prévue pour la version {} : {}", ligne.getId(), ex.toString());
                return;
            }
        }
    }
}

```

### producer/JournalTrajet.java

```java
package tn.esprit.tabaani.covoiturageservice.producer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.tabaani.covoiturageservice.dto.TrajetEvent;
import tn.esprit.tabaani.covoiturageservice.entities.Trajet;
import tn.esprit.tabaani.covoiturageservice.entities.TrajetOutbox;
import tn.esprit.tabaani.covoiturageservice.repositories.TrajetOutboxRepository;
import tools.jackson.databind.ObjectMapper;

@Service
public class JournalTrajet {

    private final TrajetOutboxRepository repository;
    private final ObjectMapper mapper;

    public JournalTrajet(TrajetOutboxRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enregistrer(Trajet trajet, TrajetEvent.Type type) {
        // L'identifiant généré sert de version globale. Le JSON est figé avant le commit.
        TrajetOutbox ligne = repository.save(new TrajetOutbox());
        ligne.setPayload(mapper.writeValueAsString(TrajetEvent.creer(trajet, type, ligne.getId())));
    }
}

```

### config/RabbitMQConfig.java

```java
package tn.esprit.tabaani.covoiturageservice.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitMQConfig {

    public static final String TRAJET_QUEUE = "trajetQueue";
    public static final String EVENEMENTS = "trajet.evenements.v1";

    @Bean
    public Queue evenementsTrajet() {
        return new Queue(EVENEMENTS, true);
    }

    @Bean
    public Queue trajetQueue() {
        return new Queue(TRAJET_QUEUE, true);
    }
}

```

### producer/TrajetProducer.java

Cette classe publie du texte sur `trajetQueue`. Pour recevoir le JSON A1 sur `trajet.evenements.v1`, se référer à `RelaisTrajet` ci-dessus.

```java
package tn.esprit.tabaani.covoiturageservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import static tn.esprit.tabaani.covoiturageservice.config.RabbitMQConfig.TRAJET_QUEUE;

@Component
public class TrajetProducer {

    private static final Logger log = LoggerFactory.getLogger(TrajetProducer.class);
    private final RabbitTemplate rabbitTemplate;

    public TrajetProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publier(String depart, String destination) {
        String message = "Nouveau trajet disponible : " + depart + " vers " + destination;
        try {
            rabbitTemplate.convertAndSend(TRAJET_QUEUE, message);
            log.info("Publication envoyée vers {} : {}", TRAJET_QUEUE, message);
        } catch (AmqpException ex) {
            log.error("Trajet enregistré, échec de publication vers {} : {}", TRAJET_QUEUE, message, ex);
        }
    }
}

```
