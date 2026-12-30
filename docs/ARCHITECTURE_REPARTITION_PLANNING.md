# Architecture, répartition et planning — Tabaani (Location de voitures)

Livrable de la **Séance 4** (« diagramme d'architecture, répartition, planning ») et du **Prosit 2** (conception de l'architecture microservices).

## 1. Diagramme d'architecture

![Architecture](diagrammes/architecture.png)

Fichiers : `diagrammes/architecture.png` (à insérer dans le dossier technique), `architecture.svg`, source `architecture.dot` (régénérer : `dot -Tpng -Gdpi=130 architecture.dot -o architecture.png`).

## 2. Du monolithe aux microservices (Prosit 1 → Prosit 2)

Un monolithe « Location de voitures » mélangerait catalogue, comptes, paiements et notifications dans un seul déploiement. Limites constatées dans l'audit du monolithe JobBoard et applicables ici : couplage fort entre modules, déploiement tout-ou-rien, une seule technologie, montée en charge uniforme (alors que seules les réservations sont très sollicitées), une panne du paiement qui bloque tout.

Découpage par **domaine métier** (une responsabilité, une base, un déploiement par service) :

| Microservice | Responsabilité | Techno | Données |
|---|---|---|---|
| VEHICLE-RENTAL-SERVICE ×2 | véhicules, disponibilités, réservations, états des lieux | Spring Boot | `vehicle_rental_db` |
| USER-SERVICE | clients, propriétaires, agents | Spring Boot | `user_db` |
| PAYMENT-SERVICE | cautions (saga) | Spring Boot | `payment_db` |
| NOTIFICATION-SERVICE | notifications issues des événements | **Node.js** | en mémoire |
| ORCHESTRATOR-SERVICE | vue unifiée réservation + caution | **Python** | aucune |
| API-GATEWAY / EUREKA / KEYCLOAK | point d'entrée, découverte, identité | infra | — |

Principes appliqués : autonomie, découplage (références logiques `customerId`/`reservationId`, pas de clé étrangère inter-services), responsabilité unique, déploiement indépendant (un conteneur par service).

## 3. Interactions entre microservices

| De → Vers | Mode | Pourquoi |
|---|---|---|
| Client → Gateway → MS | REST + JWT | point d'entrée unique, authentification centralisée |
| VEHICLE-RENTAL → USER | **synchrone** (OpenFeign) | le locataire doit être validé avant de répondre (400 / 503 immédiats) |
| VEHICLE-RENTAL → PAYMENT → VEHICLE-RENTAL | **asynchrone** (RabbitMQ) | la caution est un traitement long, sans couplage temporel (réponse 202) |
| PAYMENT → NOTIFICATION | **asynchrone** (RabbitMQ) | notifier sans que PAYMENT connaisse NOTIFICATION |
| ORCHESTRATOR → VEHICLE-RENTAL, PAYMENT | REST via Eureka | agrégation de données de plusieurs services |

## 4. Répartition (à compléter avec les noms de l'équipe)

Mohamed Gharsa est responsable du MS Location de voitures. Les autres lignes sont **une proposition** à ajuster selon le nombre de membres et ce que chacun a déjà développé.

| Responsable | Microservice / composant | Ce qui est fait dans le dépôt |
|---|---|---|
| **Mohamed Gharsa** | VEHICLE-RENTAL-SERVICE (+ intégration Feign / RabbitMQ / sécurité de son MS) | complet |
| [Membre 2] | USER-SERVICE | complet (à reprendre ou remplacer par son MS existant) |
| [Membre 3] | PAYMENT-SERVICE | complet (idem) |
| [Membre 4] | NOTIFICATION-SERVICE (Node.js) ou ORCHESTRATOR-SERVICE (Python) = MS commun, techno différente | complets |
| [Tous / un membre] | Infra : Eureka, API Gateway, Keycloak, Docker Compose, Postman | complets |

Règle de collaboration : une branche Git par microservice, pull request relue par un autre membre, noms des membres dans le README.

## 5. Planning (une ligne par séance ; ajouter les dates réelles de ton groupe)

| Séance | Contenu de la fiche | Livrable | Où dans le dépôt | État |
|---|---|---|---|---|
| S1 | Introduction, SOA, Prosit 1 JobBoard | réponses au Prosit 1 | rapport + présentation déjà rédigés (hors dépôt) | fait |
| S2 | API REST + Swagger, Atelier 1 | CRUD documenté | `/api/vehicules`, `/api/locations`, Swagger | fait |
| S3 | Migration microservices, Prosit 2 | architecture du mini-projet | ce document + diagramme | fait |
| S4 | Eureka + Actuator, Atelier 2 ; conception équipe | code Git, diagramme, répartition, planning | `eureka-server`, MS clients, activité Node/Python | fait (captures à faire sur ta machine) |
| S5 | API Gateway, Atelier 3 | code Git | `api-gateway` | fait |
| S6 | OpenFeign, Atelier 4 | code Git | `client/UserClient` | fait |
| S7 | RabbitMQ, Atelier 6 | code Git | `messaging/`, `payment-service`, `notification-service` | fait |
| S8 | Keycloak, Atelier 9 | code Git | `keycloak/`, `SecurityConfig` | fait |
| S9 | Docker Compose, Atelier 10 | code Git | `docker-compose.yml`, Dockerfiles | fait (à exécuter sur ta machine) |
| Final | Mini-projet + soutenance (40 % de la note) | démo + oral | `postman/`, `scripts/smoke-test-full.sh` | à préparer |

« Fait » signifie écrit dans le dépôt ; chaque étape reste à **exécuter et valider sur ta machine** avant la présentation.
