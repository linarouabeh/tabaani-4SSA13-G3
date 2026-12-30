# Tabaani — Microservice Lieux & Découverte

**ESPRIT — Architecture Web Distribuée**

| Information | Description |

|---|---|

| Projet | Tabaani |

| Classe | 4SSA13 |

| Groupe | 3 |

| Microservice | Lieux & Découverte |

| Responsable | Ibtissem Sghaier |

| Branche Git | `Lieux-decouverte` |

| Version | 0.0.1-SNAPSHOT |

## 1. Présentation

Tabaani est une application d'organisation de voyages basée sur une architecture microservices.

Le microservice Lieux & Découverte permet aux utilisateurs de découvrir des destinations, consulter leurs informations, gérer les lieux touristiques et bénéficier de recommandations adaptées à leurs voyages.

Il communique avec les autres microservices à travers des API REST et des événements RabbitMQ.

## 2. Objectifs

- Centraliser les informations relatives aux lieux touristiques.

- Faciliter la découverte de nouvelles destinations.

- Gérer les catégories, tags, photos et avis.

- Vérifier la compatibilité des lieux avec les itinéraires.

- Optimiser les solutions de transport.

- Recommander du matériel adapté aux activités.

- Gérer les fermetures et proposer des lieux de remplacement.

- Assurer la cohérence des données lors des communications distribuées.

- Améliorer la disponibilité et la résilience du microservice.

## 3. Technologies utilisées

| Technologie | Version / rôle |

|---|---|

| Java | 17 |

| Spring Boot | 4.0.9 |

| Spring Cloud | 2025.1.5 |

| Spring Data JPA | Persistance des données |

| Hibernate | Mapping objet-relationnel |

| PostgreSQL | Base de données principale |

| H2 | Base de données de test |

| Maven | Gestion des dépendances et compilation |

| Spring Cloud Netflix Eureka | Service Discovery |

| Spring Cloud Gateway | Point d'entrée des API |

| OpenFeign | Communication synchrone |

| Spring Cloud LoadBalancer | Répartition des requêtes |

| Resilience4j | Résilience et Circuit Breaker |

| RabbitMQ | Communication asynchrone |

| Spring AMQP | Intégration RabbitMQ |

| Spring Boot Actuator | Supervision |

| Springdoc OpenAPI | 3.0.3 |

| Angular CLI | 22.3.0 |

| Docker | Exécution locale de RabbitMQ |

| PowerShell et Postman | Tests fonctionnels |

| Git et GitHub | Gestion des versions |

## 4. Architecture technique

Le microservice utilise une architecture en couches séparant les responsabilités métier, la persistance, les communications et l'exposition des API.

### Architecture générale

```mermaid

flowchart TD

&#x20;   FRONT\[Frontend Angular - 4200]

&#x20;   GW\[API Gateway - 8888]

&#x20;   E1\[Eureka peer1 - 8761]

&#x20;   E2\[Eureka peer2 - 8762]

&#x20;   L1\[Lieux instance 1 - 8080]

&#x20;   L2\[Lieux instance 2 - 8090]

&#x20;   DB\[(PostgreSQL)]

&#x20;   RMQ\[RabbitMQ]

&#x20;   DLQ\[Dead Letter Queue]

&#x20;   COV\[Microservice Covoiturage]

&#x20;   EXT\[Autres microservices]

&#x20;   FRONT --> GW

&#x20;   GW --> L1

&#x20;   GW --> L2

&#x20;   E1 <--> E2

&#x20;   L1 -. Enregistrement .-> E1

&#x20;   L2 -. Enregistrement .-> E2

&#x20;   GW -. Discovery .-> E1

&#x20;   L1 --> DB

&#x20;   L2 --> DB

&#x20;   L1 <-->|OpenFeign| COV

&#x20;   L2 <-->|OpenFeign| COV

&#x20;   COV --> RMQ

&#x20;   RMQ --> L1

&#x20;   RMQ --> L2

&#x20;   L1 -->|Outbox| RMQ

&#x20;   L2 -->|Outbox| RMQ

&#x20;   RMQ --> DLQ

&#x20;   RMQ -. Evenements .-> EXT

```

Ce diagramme représente l'architecture prévue et les principaux composants utilisés. L'intégration complète avec tous les microservices du groupe reste à valider.

### Architecture en couches

```mermaid

flowchart TD

&#x20;   A\[Controllers REST]

&#x20;   B\[Services métier]

&#x20;   C\[Repositories JPA]

&#x20;   D\[(PostgreSQL)]

&#x20;   E\[DTO et validation]

&#x20;   F\[Clients OpenFeign]

&#x20;   G\[Microservices externes]

&#x20;   H\[Consumers RabbitMQ]

&#x20;   I\[Transactional Outbox]

&#x20;   J\[RabbitMQ]

&#x20;   A --> E

&#x20;   E --> B

&#x20;   B --> C

&#x20;   C --> D

&#x20;   B --> F

&#x20;   F --> G

&#x20;   J --> H

&#x20;   H --> B

&#x20;   B --> I

&#x20;   I --> J

```

## 5. Modèle de données

### Entités métier principales

| Entité | Responsabilité |

|---|---|

| Lieu | Informations relatives aux destinations |

| Categorie | Classification des lieux |

| Tag | Caractéristiques et mots-clés |

| Photo | Galerie des lieux |

| Avis | Évaluations et commentaires |

### Associations principales

- Une catégorie peut contenir plusieurs lieux.

- Un lieu appartient à une catégorie.

- Un lieu peut être associé à plusieurs tags.

- Un tag peut être associé à plusieurs lieux.

- Un lieu peut posséder plusieurs photos.

- Un lieu peut recevoir plusieurs avis.

Le modèle a également été enrichi pour prendre en charge les offres de covoiturage, les fermetures, les visites planifiées, la modération et les événements Outbox.

### Diagramme de classes initial

![Diagramme de classes](../../Documentation/Diagrams/lieux-decouverte-classes.drawio.png)

Le diagramme existant doit être actualisé pour représenter toutes les nouvelles entités et fonctionnalités.

## 6. Fonctionnalités implémentées

### 6.1. Gestion des lieux

- Création d'un lieu.

- Consultation des lieux.

- Consultation d'un lieu par identifiant.

- Modification d'un lieu.

- Suppression d'un lieu.

- Validation des données.

### 6.2. Gestion des catégories

- Création.

- Consultation.

- Modification.

- Suppression.

- Classification des lieux.

### 6.3. Gestion des tags

- Création et consultation.

- Modification et suppression.

- Association des tags aux lieux.

### 6.4. Gestion des photos

- Ajout de photos.

- Consultation des photos.

- Modification et suppression.

- Galerie avec miniatures.

### 6.5. Gestion des avis

- Ajout d'un avis.

- Consultation des avis d'un lieu.

- Modification d'un avis.

- Suppression d'un avis.

### 6.6. Compatibilité avec un itinéraire

Cette fonctionnalité permet d'évaluer la compatibilité d'un lieu avec un itinéraire de voyage.

### 6.7. Optimisation du transport

Cette fonctionnalité permet de rechercher des solutions de transport adaptées aux besoins des voyageurs.

Elle exploite notamment les offres de covoiturage disponibles et prévoit une solution alternative liée à la location de voitures.

Un scénario fonctionnel réalisé précédemment a permis de proposer une solution de covoiturage pour sept voyageurs, répartis entre deux offres de quatre et trois places.

### 6.8. Recommandation de matériel

Cette fonctionnalité permet de recommander du matériel adapté aux besoins associés à un lieu ou à une activité.

### 6.9. Gestion des fermetures

- Enregistrement d'une fermeture.

- Consultation des fermetures.

- Vérification de la disponibilité d'un lieu.

- Suppression d'une fermeture.

- Prise en compte des communications asynchrones.

### 6.10. Remplacement d'un lieu

Cette fonctionnalité permet de proposer des alternatives lorsqu'un lieu doit être remplacé dans un voyage.

### 6.11. Planification des visites

- Création d'une visite planifiée.

- Consultation d'une visite.

- Gestion des collisions et de la concurrence.

- Gestion transactionnelle.

### 6.12. Modération des photos

- Consultation des dossiers de modération.

- Recherche d'un dossier par photo.

- Traitement des événements de signalement de photos.

### 6.13. Offres de covoiturage

- Consultation des offres.

- Recommandation des offres.

- Synchronisation des informations à travers les événements RabbitMQ.

- Gestion de la disponibilité.

- Gestion des annulations et suppressions.

- Protection contre les événements dupliqués et obsolètes.

## 7. API REST

URL directe du microservice :

- Instance 1 : `http://localhost:8080`

- Instance 2 : `http://localhost:8090`

### Gestion des lieux

| Méthode | Endpoint |

|---|---|

| POST | `/api/lieux` |

| GET | `/api/lieux` |

| GET | `/api/lieux/{id}` |

| PUT | `/api/lieux/{id}` |

| DELETE | `/api/lieux/{id}` |

### Gestion des catégories

| Méthode | Endpoint |

|---|---|

| POST | `/api/categories` |

| GET | `/api/categories` |

| GET | `/api/categories/{id}` |

| PUT | `/api/categories/{id}` |

| DELETE | `/api/categories/{id}` |

### Gestion des tags

| Méthode | Endpoint |

|---|---|

| POST | `/api/tags` |

| GET | `/api/tags` |

| GET | `/api/tags/{id}` |

| PUT | `/api/tags/{id}` |

| DELETE | `/api/tags/{id}` |

### Gestion des photos

| Méthode | Endpoint |

|---|---|

| GET | `/api/lieux/{lieuId}/photos` |

| GET | `/api/lieux/{lieuId}/photos/{photoId}` |

| POST | `/api/lieux/{lieuId}/photos` |

| PUT | `/api/lieux/{lieuId}/photos/{photoId}` |

| DELETE | `/api/lieux/{lieuId}/photos/{photoId}` |

### Gestion des avis

| Méthode | Endpoint |

|---|---|

| GET | `/api/lieux/{lieuId}/avis` |

| GET | `/api/lieux/{lieuId}/avis/{avisId}` |

| POST | `/api/lieux/{lieuId}/avis` |

| PUT | `/api/lieux/{lieuId}/avis/{avisId}` |

| DELETE | `/api/lieux/{lieuId}/avis/{avisId}` |

### Fonctionnalités métier avancées

| Méthode | Endpoint |

|---|---|

| POST | `/api/lieux/{id}/compatibilite-itineraire` |

| POST | `/api/lieux/{lieuId}/optimisation-transport` |

| POST | `/api/lieux/{id}/recommandation-materiel` |

| POST | `/api/lieux/{lieuId}/remplacement` |

### Gestion des fermetures

| Méthode | Endpoint |

|---|---|

| POST | `/api/lieux/{lieuId}/fermetures` |

| GET | `/api/lieux/{lieuId}/fermetures` |

| GET | `/api/lieux/{lieuId}/disponibilite` |

| DELETE | `/api/lieux/{lieuId}/fermetures/{fermetureId}` |

### Offres de covoiturage

| Méthode | Endpoint |

|---|---|

| GET | `/api/offres-covoiturage/recommandations` |

| GET | `/api/offres-covoiturage/{trajetId}` |

### Modération des photos

| Méthode | Endpoint |

|---|---|

| GET | `/api/moderation-photos/{dossierId}` |

| GET | `/api/moderation-photos/photo/{photoId}` |

### Visites planifiées

| Méthode | Endpoint |

|---|---|

| POST | `/api/visites-planifiees` |

| GET | `/api/visites-planifiees/{id}` |

Le microservice expose 39 mappings REST répartis entre 13 controllers.

## 8. Communication synchrone — OpenFeign

OpenFeign permet au microservice Lieux & Découverte d'interroger les autres microservices sans construire manuellement chaque requête HTTP.

### Exemple : optimisation du transport

```mermaid

sequenceDiagram

&#x20;   participant U as Utilisateur

&#x20;   participant G as API Gateway

&#x20;   participant L as Lieux

&#x20;   participant C as Covoiturage

&#x20;   U->>G: Demande optimisation transport

&#x20;   G->>L: Requete REST

&#x20;   L->>C: Recherche trajets disponibles

&#x20;   C-->>L: Offres disponibles

&#x20;   L->>L: Calcul de la solution

&#x20;   L-->>G: Resultat optimisation

&#x20;   G-->>U: Solution proposee

```

Le client OpenFeign Covoiturage utilise le nom du service enregistré dans Eureka.

La recherche des trajets disponibles utilise notamment :

- Le lieu de départ.

- La destination.

- La date et l'heure minimales de départ.

- La date et l'heure maximales d'arrivée.

### Résilience

Le projet intègre :

- Spring Cloud LoadBalancer.

- Resilience4j.

- Circuit Breaker.

- Délais de connexion et de lecture.

- Gestion des indisponibilités.

- Mécanismes de fallback selon les fonctionnalités.

L'intégration complète de tous les fallbacks doit être confirmée par des tests distribués.

## 9. Communication asynchrone — RabbitMQ

RabbitMQ permet aux microservices d'échanger des événements sans dépendre d'une réponse HTTP immédiate.

### Communication A1 — Événements de covoiturage

Le microservice Lieux & Découverte consomme les événements de trajets afin de maintenir une représentation locale des offres de covoiturage.

| Élément | Configuration |

|---|---|

| Queue principale | `trajet.evenements.v1` |

| Dead Letter Queue | `trajet.evenements.v1.dlq` |

| Virtual host | `/` |

| Acknowledge mode | AUTO |

| Consommateurs par instance | 1 |

| Prefetch | 1 |

| Requeue des messages rejetés | false |

| Connection timeout | 5 secondes |

| Recovery interval | 5 secondes |

### Architecture RabbitMQ A1

```mermaid

flowchart TD

&#x20;   C\[Covoiturage]

&#x20;   Q\[trajet.evenements.v1]

&#x20;   L1\[Lieux instance 8080]

&#x20;   L2\[Lieux instance 8090]

&#x20;   DB\[(PostgreSQL partage)]

&#x20;   D\[trajet.evenements.v1.dlq]

&#x20;   C --> Q

&#x20;   Q --> L1

&#x20;   Q --> L2

&#x20;   L1 --> DB

&#x20;   L2 --> DB

&#x20;   L1 -. Rejet .-> D

&#x20;   L2 -. Rejet .-> D

```

Les deux instances agissent comme consommateurs concurrents de la même queue. Elles partagent la même base PostgreSQL.

Un message est normalement distribué à un consommateur disponible, et non systématiquement aux deux instances.

### Événements pris en charge

Les scénarios A1 testés comprennent notamment :

- `TRAJET_MODIFIE`

- `DISPONIBILITE_MODIFIEE`

- `TRAJET_ANNULE`

- `TRAJET_SUPPRIME`

### Autres communications asynchrones

Le projet contient également des mécanismes liés :

- Aux suppressions de lieux.

- Aux fermetures de lieux.

- Aux annulations de trajets.

- Aux signalements de photos.

Leur validation complète entre producteurs et consommateurs reste à finaliser.

## 10. Fiabilité du traitement des événements

### Idempotence

Un même événement peut être livré plusieurs fois par RabbitMQ.

Le traitement idempotent permet d'éviter qu'un événement déjà traité modifie une deuxième fois les données.

### Versionnement

Les événements de trajet possèdent une version permettant de distinguer les modifications récentes des modifications obsolètes.

Une ancienne version ne doit pas écraser un état plus récent.

### Suppression logique

Lorsqu'un trajet est supprimé, son état local permet de conserver l'information de suppression.

Un événement ancien ne doit pas réactiver un trajet déjà supprimé.

### Gestion de la concurrence

Le microservice contient des mécanismes de verrouillage et des tests de concurrence afin de protéger les opérations sensibles lorsque plusieurs instances accèdent simultanément aux mêmes données.

### Dead Letter Queue

Lorsqu'un message invalide est rejeté, la configuration RabbitMQ permet de le rediriger vers une DLQ.

Cette approche permet d'isoler les messages problématiques sans bloquer le traitement normal de la queue principale.

## 11. Transactional Outbox

Le pattern Transactional Outbox permet de réduire le risque d'incohérence entre une transaction PostgreSQL et la publication d'un événement RabbitMQ.

Le principe consiste à enregistrer la modification métier et l'événement Outbox dans la même transaction locale, puis à publier l'événement séparément.

```mermaid

flowchart TD

&#x20;   A\[Operation metier]

&#x20;   B\[Transaction PostgreSQL]

&#x20;   C\[Donnees metier]

&#x20;   D\[Evenement Outbox]

&#x20;   E\[Outbox Publisher]

&#x20;   F\[RabbitMQ]

&#x20;   G\[Microservices consommateurs]

&#x20;   A --> B

&#x20;   B --> C

&#x20;   B --> D

&#x20;   D --> E

&#x20;   E --> F

&#x20;   F --> G

```

### Composants présents

- OutboxEvent.

- OutboxService.

- OutboxPublisher.

- LieuProducer.

- Tests de concurrence et de publication.

### Objectifs

- Réduire le risque de perte d'événements.

- Assurer la cohérence transactionnelle locale.

- Permettre une publication différée.

- Gérer les échecs temporaires de publication.

Le pattern Outbox ne garantit pas à lui seul une livraison exactement une fois. Les consommateurs doivent également gérer les doublons.

## 12. Service Discovery — Eureka

Deux serveurs Eureka sont utilisés dans l'environnement local.

| Serveur | Port |

|---|---|

| Eureka peer1 | 8761 |

| Eureka peer2 | 8762 |

Deux instances Lieux & Découverte sont configurées.

| Instance | Port |

|---|---|

| Instance 1 | 8080 |

| Instance 2 | 8090 |

Les deux instances utilisent le même nom de service :

`lieux-decouverte-service`

Eureka permet la découverte dynamique des instances disponibles.

### Captures

![Eureka peer1](../../Documentation/Screenshots/eureka-peer1.png)

![Eureka peer2](../../Documentation/Screenshots/eureka-peer2.png)

Ces captures correspondent aux vérifications réalisées lors de la configuration initiale d'Eureka.

## 13. API Gateway

L'API Gateway centralise l'accès aux microservices.

Adresse locale :

`http://localhost:8888`

Le routage vers Lieux & Découverte utilise le nom du service enregistré dans Eureka.

```yaml

uri: lb://lieux-decouverte-service

```

Le préfixe Gateway `/lieux` est retiré avant la transmission au microservice.

Exemple :

`http://localhost:8888/lieux/api/lieux`

La configuration Gateway comprend également des routes vers d'autres microservices du projet.

## 14. Supervision — Spring Boot Actuator

| Endpoint | Description |

|---|---|

| `/actuator/health` | État de santé |

| `/actuator/info` | Informations de l'application |

| `/actuator/metrics` | Métriques disponibles |

| `/actuator/metrics/jvm.memory.used` | Mémoire JVM |

| `/actuator/metrics/http.server.requests` | Statistiques HTTP |

| `/actuator/loggers` | Gestion des logs |

### Vérification des instances

- http://localhost:8080/actuator/health

- http://localhost:8090/actuator/health

### Captures historiques

Les captures suivantes ont été réalisées pendant les premiers essais avec H2.

![Actuator Health](../../Documentation/Screenshots/actuator-health.png)

![Actuator Info](../../Documentation/Screenshots/actuator-info.png)

![Actuator Metrics](../../Documentation/Screenshots/actuator-metrics.png)

![Actuator Loggers](../../Documentation/Screenshots/actuator-loggers.png)

## 15. Documentation Swagger

Le projet utilise Springdoc OpenAPI pour documenter les API REST.

Adresses locales standard à vérifier après démarrage :

- http://localhost:8080/swagger-ui/index.html

- http://localhost:8080/v3/api-docs

- http://localhost:8090/swagger-ui/index.html

## 16. Configuration PostgreSQL

### Base principale

| Paramètre | Valeur |

|---|---|

| Host | localhost |

| Port | 5432 |

| Database | tabaani_lieux |

| Username | postgres |

| Password | Variable DB_PASSWORD |

```properties

spring.datasource.url=jdbc:postgresql://localhost:5432/tabaani\_lieux

spring.datasource.username=postgres

spring.datasource.password=${DB\_PASSWORD}

spring.jpa.hibernate.ddl-auto=update

```

Les deux instances partagent la même base PostgreSQL.

PostGIS n'est pas considéré comme installé ou validé dans cette version de la documentation.

### Capture PostgreSQL

![Lieu enregistré dans PostgreSQL](../../Documentation/Screenshots/postgresql-lieu.png)

## 17. Variables d'environnement

| Variable | Description |

|---|---|

| `DB_PASSWORD` | Mot de passe PostgreSQL |

| `RABBITMQ_PASSWORD` | Mot de passe RabbitMQ principal |

| `A1_RABBITMQ_ENABLED` | Activation de la communication A1 |

| `A1_RABBITMQ_PASSWORD` | Mot de passe RabbitMQ A1 |

| `SERVICE_IP` | Adresse IP annoncée par l'instance |

Pour activer A1, définir :

```powershell

$env:A1\_RABBITMQ\_ENABLED = "true"

```

Configurer les mots de passe localement dans les variables d'environnement ou dans les configurations IntelliJ.

Aucun véritable mot de passe ne doit être enregistré dans Git.

## 18. Démarrage local

### Prérequis

- JDK 17.

- IntelliJ IDEA ou Maven Wrapper.

- PostgreSQL.

- Docker.

- RabbitMQ.

- Node.js et npm pour Angular.

- Variables d'environnement configurées.

- Queues et politiques RabbitMQ nécessaires configurées.

### Ordre de lancement

1. PostgreSQL.

2. RabbitMQ.

3. Eureka peer1.

4. Eureka peer2.

5. Lieux & Découverte instance 1.

6. Lieux & Découverte instance 2.

7. Microservices métier nécessaires.

8. API Gateway.

9. Frontend Angular.

### Lancement du Backend

Depuis le dossier du microservice :

```powershell

.\\mvnw.cmd spring-boot:run

```

Pour lancer la deuxième instance dans un autre terminal :

```powershell

.\\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8090"

```

Les variables d'environnement doivent être disponibles dans chaque terminal ou configuration de lancement.

### Vérification RabbitMQ

```powershell

docker exec tabaani-rabbitmq rabbitmqctl list\_queues name messages\_ready messages\_unacknowledged consumers

```

Vérification des politiques :

```powershell

docker exec tabaani-rabbitmq rabbitmqctl list\_policies

```

RabbitMQ Management :

`http://localhost:15672`

## 19. Frontend Angular

Emplacement :

`Frontend/tabaani-front`

### Fonctionnalités intégrées

- Liste des lieux.

- Détails des lieux.

- Galerie de photos.

- Lieux similaires.

- Compatibilité avec un itinéraire.

- Gestion des fermetures.

- Recommandation de matériel.

- Remplacement d'un lieu.

- Intégration des services REST.

### Installation

```powershell

npm ci

```

### Démarrage

```powershell

npm start

```

Ou :

```powershell

npx ng serve

```

Adresse :

`http://localhost:4200`

### Compilation

```powershell

npm run build

```

### Résultat du build du 25 décembre 2026

| Indicateur | Résultat |

|---|---|

| Compilation | Réussie |

| Temps | 4,769 secondes |

| Bundle initial | 708,84 kB |

| Taille de transfert estimée | 167,91 kB |

| Budget initial | 500 kB |

Les avertissements concernent le dépassement du budget et la résolution de deux feuilles de style pendant la compilation.

Les fichiers `bootstrap.min.css` et `style.css` ont été retrouvés dans les assets générés.

Le chargement effectif des styles et les parcours fonctionnels dans le navigateur restent à vérifier.

## 20. Stratégie de tests

Le microservice contient 44 classes de test couvrant plusieurs niveaux de validation.

### Tests unitaires

- Services métier.

- Validation des DTO.

- Optimisation du transport.

- Recommandation de matériel.

- Remplacement des lieux.

- Gestion des fermetures.

- Gestion des avis, photos, catégories et tags.

- Consumers RabbitMQ.

- Producteurs d'événements.

- Outbox.

### Tests d'intégration

- Transactions PostgreSQL.

- Concurrence.

- Offres de covoiturage.

- Fermetures.

- Visites planifiées.

- Collisions.

- Outbox.

### Profils de test

| Profil | Base |

|---|---|

| test | H2 en mémoire |

| integration | PostgreSQL |

La base PostgreSQL dédiée aux tests est :

`tabaani_lieux_test`

Les profils de test désactivent notamment Eureka, les consommateurs RabbitMQ standards et le scheduler Outbox.

Pour isoler également la connexion RabbitMQ A1, s'assurer que `A1_RABBITMQ_ENABLED=false`.

### Exécution

```powershell

.\\mvnw.cmd test

```

La base PostgreSQL de test doit être disponible lorsque les tests d'intégration qui en dépendent sont exécutés.

Attention : le profil d'intégration utilise `ddl-auto=create-drop`. Il ne doit jamais être connecté à la base principale.

## 21. Résultats des tests fonctionnels RabbitMQ A1

Les tests suivants ont été réalisés avec deux instances Lieux & Découverte et une base PostgreSQL partagée.

| Test | Scénario | Résultat |

|---|---|---|

| 5 | Modification de disponibilité et réintégration | PASS |

| 6 | Réception d'un événement dupliqué | PASS |

| 7 | Réception d'une ancienne version | PASS |

| 8 | Annulation d'un trajet | PASS |

| 9 | Suppression logique d'un trajet | PASS |

| 10 | Protection contre la réactivation par un ancien événement | PASS |

| 11 | Message JSON invalide et redirection DLQ | PASS |

### État final vérifié sur les deux instances

| Propriété | Valeur |

|---|---|

| Version | 7 |

| Places disponibles enregistrées | 2 |

| Disponible | false |

| Suppression logique | true |

| Statut | ANNULE |

| Motif | SUPPRIME |

### Vérification de la DLQ

Après l'envoi d'un message JSON invalide :

| Indicateur | Résultat |

|---|---|

| Messages en attente dans la queue principale | 0 |

| Messages non acquittés | 0 |

| Consommateurs de la queue principale | 2 |

| Messages dans la DLQ A1 | 1 |

| Motif RabbitMQ x-death | rejected |

| Nombre x-death observé | 1 |

| Modification incorrecte des données métier | Non |

Le message invalide a été retrouvé dans la DLQ et son contenu a été vérifié.

Le compteur x-death correspond au nombre de dead-letterings observés et non nécessairement au nombre total de tentatives de traitement.

Ces tests ont utilisé une publication simulée depuis PowerShell. Ils valident le comportement du consommateur A1 dans les scénarios testés, mais ne remplacent pas un test complet avec le véritable producteur Covoiturage.

## 22. Sécurité et configuration

Les mots de passe PostgreSQL et RabbitMQ sont externalisés.

Les fichiers locaux de configuration IntelliJ et les fichiers temporaires ne doivent pas être ajoutés au dépôt.

Les endpoints Actuator et RabbitMQ Management sont utilisés dans un environnement local de développement. Leur exposition doit être sécurisée avant un déploiement en production.

L'intégration complète de Keycloak reste à finaliser.

## 23. État d'avancement

| Fonctionnalité | État |

|---|---|

| CRUD des entités principales | Implémenté |

| Fonctionnalités métier avancées | Implémentées |

| PostgreSQL | Configuré et testé |

| Eureka avec deux serveurs | Configuré et testé |

| Deux instances Lieux | Configurées et testées |

| Actuator | Configuré |

| API Gateway | Intégrée |

| OpenFeign | Implémenté |

| Resilience4j | Intégré |

| RabbitMQ A1 | Scénarios 5 à 11 validés |

| Idempotence A1 | Testée |

| Versionnement A1 | Testé |

| DLQ A1 | Testée |

| Transactional Outbox | Implémenté |

| Frontend Angular | Compilation réussie |

| Communications F5, F6 et F7 | Validation complète à finaliser |

| Intégration réelle avec tous les producteurs | À finaliser |

| Dockerisation complète | À finaliser |

| Keycloak | À finaliser |

| Tests fonctionnels frontend | À finaliser |

| Tests distribués de bout en bout | À finaliser |

## 24. Gestion des versions

Le développement du microservice est réalisé sur la branche :

`Lieux-decouverte`

### Commits principaux

| Commit | Description |

|---|---|

| `4aa3ebb` | Fonctionnalités Backend, RabbitMQ, Outbox et tests |

| `f374ac7` | Fonctionnalités Frontend et intégration Gateway |

Les modifications sont destinées à la branche Lieux-decouverte. Aucun merge automatique vers main n'est prévu.

## 25. Conclusion

Le microservice Lieux & Découverte constitue une composante métier de Tabaani.

Il associe des fonctionnalités de gestion des destinations, des recommandations et des mécanismes de communication distribuée.

L'utilisation d'Eureka, OpenFeign, RabbitMQ, PostgreSQL, Actuator et du pattern Transactional Outbox permet de mettre en pratique les concepts étudiés dans le module Architecture Web Distribuée.

Les prochaines étapes concernent la validation complète des interactions entre microservices, la Dockerisation, la sécurisation avec Keycloak et les tests de bout en bout.

---

**Projet académique Tabaani — ESPRIT — 4SSA13 — Groupe 3**

**Microservice Lieux & Découverte — Ibtissem Sghaier**

---

## 26. Conteneurisation avec Docker

Le microservice Lieux & Découverte et les composants nécessaires à son déploiement ont été conteneurisés avec Docker.

### 26.1. Images Docker

| Composant | Image | Technologie |
|---|---|---|
| Lieux & Découverte | tabaani/lieux-decouverte-service:1.0.0 | Spring Boot / Java 17 |
| Eureka Server | tabaani/eureka-server:1.0.0 | Spring Cloud Netflix |
| API Gateway | tabaani/gateway-service:1.0.0 | Spring Cloud Gateway |
| Frontend | tabaani/frontend:1.0.0 | Angular / Nginx |
| PostgreSQL | postgres:17 | Base de données relationnelle |
| RabbitMQ | rabbitmq:4-management | Broker de messages |

### 26.2. Dockerfiles

Les applications Java utilisent des Dockerfiles multi-stage :

- Compilation avec Maven et Java 17.
- Génération du fichier JAR.
- Exécution avec une image JRE.
- Utilisation d'un utilisateur non-root.
- Exclusion des fichiers inutiles avec .dockerignore.

Le frontend utilise également une construction multi-stage :

- Installation des dépendances Node.js.
- Compilation Angular en mode production.
- Déploiement des fichiers statiques avec Nginx.
- Reverse proxy vers l'API Gateway.

### 26.3. Construction des images

Depuis la racine du projet :

```powershell
docker build -t tabaani/lieux-decouverte-service:1.0.0 Backend/lieux-decouverte-service

docker build -t tabaani/eureka-server:1.0.0 Backend/eureka-server

docker build -t tabaani/gateway-service:1.0.0 Backend/gateway-service/gateway-service

docker build -t tabaani/frontend:1.0.0 Frontend/tabaani-front
```

Les tests applicatifs doivent être exécutés séparément, car la construction Maven des images utilise -DskipTests.

## 27. Publication des images sur Docker Hub

Les quatre images applicatives ont été publiées dans un repository Docker Hub privé :

https://hub.docker.com/r/ibtissemsghaier/tabaani-lieux-decouverte-service

| Composant | Tag distant |
|---|---|
| Lieux & Découverte | 1.0.0 |
| Eureka Server | eureka-1.0.0 |
| API Gateway | gateway-1.0.0 |
| Frontend | frontend-1.0.0 |

### Téléchargement des images

Un compte Docker Hub autorisé est nécessaire.

```powershell
docker login

docker pull ibtissemsghaier/tabaani-lieux-decouverte-service:1.0.0

docker pull ibtissemsghaier/tabaani-lieux-decouverte-service:eureka-1.0.0

docker pull ibtissemsghaier/tabaani-lieux-decouverte-service:gateway-1.0.0

docker pull ibtissemsghaier/tabaani-lieux-decouverte-service:frontend-1.0.0
```

### Attribution des tags locaux

```powershell
docker tag ibtissemsghaier/tabaani-lieux-decouverte-service:1.0.0 tabaani/lieux-decouverte-service:1.0.0

docker tag ibtissemsghaier/tabaani-lieux-decouverte-service:eureka-1.0.0 tabaani/eureka-server:1.0.0

docker tag ibtissemsghaier/tabaani-lieux-decouverte-service:gateway-1.0.0 tabaani/gateway-service:1.0.0

docker tag ibtissemsghaier/tabaani-lieux-decouverte-service:frontend-1.0.0 tabaani/frontend:1.0.0
```

Les opérations de publication et de téléchargement ont été réalisées avec succès.

## 28. Orchestration avec Docker Compose

Le fichier docker-compose.lieux.yml, situé à la racine du projet, permet d'orchestrer le périmètre Lieux & Découverte.

Le projet Compose est nommé tabaani-lieux.

### 28.1. Services

| Service | Conteneur | Port local |
|---|---|---|
| eureka-peer1 | tabaani-eureka-peer1 | 8861 |
| eureka-peer2 | tabaani-eureka-peer2 | 8862 |
| gateway | tabaani-gateway | 8988 |
| lieux-1 | tabaani-lieux-1 | 8181 |
| lieux-2 | tabaani-lieux-2 | 8182 |
| postgres | tabaani-postgres | 5433 |
| frontend | tabaani-frontend | 4280 |

RabbitMQ reste un service externe à Compose, accessible sur le réseau Docker commun.

### 28.2. Prérequis

- Docker et Docker Compose.
- Images applicatives disponibles localement.
- Image PostgreSQL 17 disponible localement.
- Réseau externe tabaani-network.
- Volume externe tabaani-postgres-data contenant le schéma PostgreSQL attendu.
- Conteneur RabbitMQ opérationnel sur le réseau commun avec l'alias rabbitmq.
- Utilisateur RabbitMQ et permissions configurés.
- Queues et politiques DLQ nécessaires déjà configurées.
- Variables d'environnement DB_PASSWORD, RABBITMQ_PASSWORD et A1_RABBITMQ_PASSWORD.

Les mots de passe ne doivent jamais être enregistrés dans Git.

Le fichier Compose réutilise une infrastructure existante. Un volume PostgreSQL vide ne suffit pas pour démarrer les applications, car Hibernate utilise le mode validate.

### 28.3. Validation

```powershell
docker compose -f docker-compose.lieux.yml config --quiet

docker compose -f docker-compose.lieux.yml config --services
```

### 28.4. Démarrage

```powershell
docker compose -f docker-compose.lieux.yml up -d --no-build --pull never
```

### 28.5. Supervision

```powershell
docker compose -f docker-compose.lieux.yml ps

docker compose ls

docker compose -f docker-compose.lieux.yml logs --tail 100
```

### 28.6. Arrêt et redémarrage

```powershell
docker compose -f docker-compose.lieux.yml stop

docker compose -f docker-compose.lieux.yml start
```

Les ressources persistantes doivent être conservées. Ne pas supprimer les volumes PostgreSQL ou RabbitMQ.

## 29. Architecture de déploiement

```mermaid
flowchart TD
    U[Utilisateur] --> F[Angular + Nginx :4280]
    F --> G[API Gateway :8988]

    G --> L1[Lieux Instance 1 :8181]
    G --> L2[Lieux Instance 2 :8182]

    E1[Eureka Peer 1 :8861] <--> E2[Eureka Peer 2 :8862]

    G -. Discovery .-> E1
    G -. Discovery .-> E2

    L1 -. Registration .-> E1
    L1 -. Registration .-> E2
    L2 -. Registration .-> E1
    L2 -. Registration .-> E2

    L1 --> DB[(PostgreSQL 17)]
    L2 --> DB

    L1 <--> R[RabbitMQ externe]
    L2 <--> R

    DB --> V1[Volume PostgreSQL]
    R --> V2[Volume RabbitMQ]
```

Tous les conteneurs utilisent le réseau tabaani-network.

Les ports présentés dans le diagramme correspondent aux ports exposés sur la machine hôte. Les communications internes utilisent les noms DNS Docker et les ports internes des services.

## 30. Migration et persistance PostgreSQL

La base tabaani_lieux a été migrée depuis PostgreSQL installé sur Windows vers PostgreSQL 17 exécuté dans Docker.

### 30.1. Procédure

1. Sauvegarde de la base avec pg_dump.
2. Création du volume tabaani-postgres-data.
3. Démarrage du conteneur PostgreSQL.
4. Restauration avec pg_restore.
5. Comparaison des nombres de lignes.
6. Comparaison des empreintes des données.
7. Vérification des séquences PostgreSQL.
8. Configuration des deux instances Lieux.
9. Test de persistance après redémarrage.
10. Migration du conteneur vers Docker Compose.

### 30.2. Résultats

| Vérification | Résultat |
|---|---|
| Tables migrées | 15/15 |
| Séquences vérifiées lors de la migration initiale | 9/9 |
| Intégrité des données | PASS |
| Persistance après redémarrage | PASS |
| Intégrité après migration Compose | PASS |

Les empreintes des 15 tables avant et après la migration Compose sont identiques.

Les deux instances Lieux utilisent la même base PostgreSQL dédiée à leur microservice.

### 30.3. Volume persistant

- Nom : tabaani-postgres-data
- Destination : /var/lib/postgresql/data
- Mode : lecture et écriture

La suppression d'un conteneur ne doit pas entraîner la suppression de son volume persistant.

Les sauvegardes de la base sont conservées en dehors du repository Git.

## 31. Intégration RabbitMQ sous Docker

Le broker RabbitMQ existant a été connecté au réseau tabaani-network.

Les deux instances Lieux utilisent le broker via le nom DNS rabbitmq et le port interne 5672.

### 31.1. Fonctionnalités validées

- Consommation des événements de covoiturage.
- Consommation concurrente par les deux instances.
- Idempotence distribuée.
- Publication des événements via Transactional Outbox.
- Conservation des queues existantes.
- Conservation des compteurs de messages pendant la migration Compose.

### 31.2. Tests réalisés

| Test | Résultat |
|---|---|
| Réception d'un événement TRAJET_CREE simulé | PASS |
| Enregistrement PostgreSQL | PASS |
| Réception du même événement par une autre instance | PASS |
| Détection du doublon | PASS |
| Conservation de l'état métier après doublon | PASS |
| Création d'une fermeture temporaire | PASS |
| Publication Outbox vers RabbitMQ | PASS |

La réception effective de l'événement de fermeture par le microservice Voyages n'a pas été testée dans ce déploiement.

### 31.3. Etat RabbitMQ après migration Compose

| Queue | Messages prêts | Consommateurs |
|---|---:|---:|
| trajet.evenements.v1 | 0 | 2 |
| lieuSupprimeQueue | 3 | 0 |
| trajet.evenements.v1.dlq | 1 | 0 |
| photoSignaleeQueue | 0 | 2 |
| lieuFermeQueue | 14 | 0 |
| trajetAnnuleQueue | 0 | 2 |
| photoSignaleeQueue.dlq | 1 | 0 |
| trajetAnnuleQueue.dlq | 2 | 0 |
| Total | 21 | 6 |

Aucun message non acquitté n'a été observé.

### 31.4. Transactional Outbox

Etat vérifié avant le basculement Compose :

- 13 événements enregistrés.
- 13 événements publiés.
- 0 événement en attente.

La sélection des événements utilise FOR UPDATE SKIP LOCKED afin de limiter les conflits entre les deux instances.

La publication repose sur une stratégie at-least-once. Les consommateurs doivent donc rester idempotents.

Les données et événements fictifs utilisés pendant les tests sont conservés. Leur traitement doit être coordonné avec les microservices concernés.

## 32. Load balancing et tolérance aux pannes

### 32.1. Répartition de charge

Le Gateway utilise Spring Cloud LoadBalancer et Eureka pour répartir les requêtes entre les deux instances Lieux.

Résultats du test réalisé avant la migration Compose :

- 20 requêtes HTTP envoyées.
- 20 réponses HTTP 200.
- 10 requêtes traitées par lieux1.
- 10 requêtes traitées par lieux2.

### 32.2. Panne d'une instance Lieux

L'arrêt de la deuxième instance a permis de vérifier que la première instance continuait à traiter les requêtes après convergence du registre Eureka.

L'instance arrêtée a ensuite été redémarrée.

### 32.3. Panne d'un serveur Eureka

L'arrêt du premier serveur Eureka a permis de vérifier :

- La disponibilité du second serveur.
- Le maintien des appels API après convergence.
- Le renouvellement des inscriptions auprès du second serveur.
- La restauration des deux registres après redémarrage.

Ces tests démontrent la capacité de reprise après convergence. Ils ne garantissent pas une absence totale d'interruption.

PostgreSQL, RabbitMQ et Gateway restent chacun déployés sur une seule instance dans ce périmètre local.

## 33. Résultats des tests de déploiement

Date de validation : 25 décembre 2026.

### 33.1. Docker Compose

| Vérification | Résultat |
|---|---|
| Syntaxe Compose | PASS |
| Services démarrés | 7/7 |
| PostgreSQL healthy | PASS |
| Instance Lieux 1 | UP |
| Instance Lieux 2 | UP |
| Eureka Peer 1 | 5 instances UP |
| Eureka Peer 2 | 5 instances UP |
| Connexion RabbitMQ | UP |
| Intégrité PostgreSQL | 15/15 tables identiques |
| Messages RabbitMQ | 21 avant et après |
| Consommateurs RabbitMQ | 6 actifs |

### 33.2. Tests HTTP après migration Compose

| Endpoint | HTTP | Nombre de lieux |
|---|---:|---:|
| http://localhost:8181/api/lieux | 200 | 11 |
| http://localhost:8182/api/lieux | 200 | 11 |
| http://localhost:8988/lieux/api/lieux | 200 | 11 |
| http://localhost:4280/api/lieux | 200 | 11 |

Le nombre de lieux comprend un lieu fictif créé pour le test Outbox.

### 33.3. Liens de supervision

- Frontend : http://localhost:4280/lieux
- Gateway : http://localhost:8988
- Eureka Peer 1 : http://localhost:8861
- Eureka Peer 2 : http://localhost:8862
- Actuator Lieux 1 : http://localhost:8181/actuator/health
- Actuator Lieux 2 : http://localhost:8182/actuator/health
- RabbitMQ Management : http://localhost:15672

### 33.4. Périmètre de validation

Le déploiement Docker Compose du périmètre Lieux & Découverte est validé.

Le déploiement simultané de tous les microservices de Tabaani n'est pas couvert par cette validation.

RabbitMQ reste externe à Compose afin de préserver l'infrastructure de messagerie existante.

Les anciens conteneurs sont conservés arrêtés pour une éventuelle récupération. Les anciens et nouveaux conteneurs PostgreSQL ne doivent jamais utiliser simultanément le même volume.

## 34. Captures d'écran du déploiement

Les captures finales seront ajoutées dans le dossier :

Documentation/Screenshots/Docker/

Elles documenteront les images Docker, Docker Compose, Eureka, Actuator, RabbitMQ, PostgreSQL, les tests HTTP et le frontend.
