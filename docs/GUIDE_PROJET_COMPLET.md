# Projet complet — Gestion des locations de voitures (Tabaani) — AWD MT-41

Couvre tous les ateliers de la fiche module (Séances 1 à 9 / Chapitres 1 à 9) sur le fil rouge « location de voitures ».

## 1. Architecture

```
Client / Postman / Swagger
        │  JWT (Keycloak, realm "tabaani")
        ▼
 API-GATEWAY :8090 ──── Eureka :8761 (registre, découverte)
   │ lb://                      ▲ enregistrement + heartbeat
   ├─► VEHICLE-RENTAL-SERVICE ×2 (:8082 / :8083)  ── MySQL vehicle_rental_db
   │        │  OpenFeign (synchrone)  ─► USER-SERVICE :8081 ── MySQL user_db
   │        │  RabbitMQ (asynchrone)
   │        ▼
   │   exchange topic "tabaani.events"
   │     deposit.requested ─► PAYMENT-SERVICE :8084 ── MySQL payment_db
   │     deposit.succeeded / deposit.failed ─► VEHICLE-RENTAL-SERVICE
   ├─► USER-SERVICE
   ├─► PAYMENT-SERVICE
   ├─► NOTIFICATION-SERVICE :8085 (Node.js, consomme RabbitMQ)
   └─► ORCHESTRATOR-SERVICE :8086 (Python, agrège Location + Paiement)
```

Décomposition par domaine métier (Prosit 2) : **Véhicules/Locations** (catalogue, disponibilités, réservations, états des lieux), **Utilisateurs** (clients, propriétaires, agents), **Paiements** (caution). Une base par service, références logiques (`ownerId`, `customerId`, `reservationId`) sans clé étrangère inter-services.

## 2. Correspondance fiche module → code

| Chapitre / Atelier | Notion | Où dans le projet |
|---|---|---|
| Ch.1 Architectures distribuées, SOA | Monolithe → microservices | Ce document §1, justification des 3 domaines |
| Ch.2 / Atelier 1 REST + Swagger | CRUD, codes HTTP, JSON, OpenAPI | `VehicleController`, `RentalController`, `UserController`, `PaymentController` ; Problem Details (400/404/409/503) ; `/swagger-ui.html` |
| Ch.3 / Prosit 2 Migration microservices | Découpage, autonomie, 1 base/service | `docs/ARCHITECTURE_REPARTITION_PLANNING.md` + diagramme |
| Ch.4 / Atelier 2 Eureka + Actuator | Découverte, observabilité | `eureka-server` (2 pairs 8761/8762), `eureka-client` dans chaque MS, `/actuator/health,metrics,info…`, 2 instances du MS Location |
| Ch.5 / Atelier 3 API Gateway | Routage, Eureka, Swagger | `api-gateway` (Spring Cloud Gateway, routes `lb://…`, Swagger UI agrégé) |
| Ch.6 / Atelier 4 OpenFeign | Communication synchrone | `client/UserClient` + `FeignCustomerVerifier` (locataire inexistant → 400, USER-SERVICE en panne → 503) |
| Ch.7 / Atelier 6 RabbitMQ | Producer, Consumer, Exchange, Queue, Routing Key | `messaging/` (rental) et `payment-service/messaging/` : saga de la caution |
| Ch.8 / Atelier 9 Keycloak | JWT, rôles, Gateway + MS sécurisés | `keycloak/tabaani-realm.json`, `security/SecurityConfig` (resource server), `api-gateway/SecurityConfig` |
| Ch.9 / Atelier 10 Docker Compose | Dockerfile, multi-conteneurs | `*/Dockerfile`, `docker-compose.yml` |

## 3. Flux métier asynchrone (saga de la caution)

1. `POST /api/locations` → OpenFeign vérifie le locataire → réservation `EN_ATTENTE_CAUTION` (**202**).
2. Après le **commit** de la transaction, publication de `deposit.requested` (`@TransactionalEventListener(AFTER_COMMIT)`).
3. PAYMENT-SERVICE consomme, enregistre le paiement (idempotent par `reservationId`), accepte si caution ≤ `payment.max-deposit` (2000) et publie `deposit.succeeded` ou `deposit.failed`.
4. VEHICLE-RENTAL-SERVICE consomme le résultat : `CONFIRMEE` ou `ANNULEE` (ignoré si l'état a déjà changé → idempotent).
5. Check-in (`CONFIRMEE → EN_COURS`) puis check-out (`EN_COURS → TERMINEE`) par un agent.

Le `PATCH /api/locations/{id}/confirmation` reste disponible pour simuler la caution sans RabbitMQ.

## 4. Rôles (Keycloak)

| Rôle | Utilisateur / mot de passe | Droits |
|---|---|---|
| CLIENT | `client` / `client123` | lire le catalogue, réserver, annuler |
| PROPRIETAIRE | `proprio` / `proprio123` | gérer les véhicules (POST/PUT/PATCH/DELETE) |
| AGENT | `agent` / `agent123` | confirmer, états des lieux |
| ADMIN | `admin` / `admin123` | tout |

Token : `scripts/token.sh client client123` (flux *password*, client public `tabaani-frontend`). Dans Swagger/Postman : `Authorization: Bearer <token>`.

## 5. Lancer

**A. Tout dans Docker** (Atelier 10)
```bash
docker compose up --build -d
./scripts/smoke-test-full.sh       # scénario complet via la Gateway (curl + jq)
```
Prérequis : **Docker Desktop démarré** (icône baleine stable). Eureka http://localhost:8761 · Swagger agrégé http://localhost:8090/swagger-ui.html · RabbitMQ http://localhost:15672 (guest/guest) · Keycloak http://localhost:8180 (admin/admin).
Premier démarrage : compter 2-3 minutes (build Maven + Keycloak).

**B. En local, sans Docker** (profil `h2`, sécurité et intégration désactivées sauf demande)
```bash
# Eureka (2 pairs), puis les MS ; ajouter -Dspring-boot.run.profiles=h2 pour éviter MySQL
cd eureka-server && mvn spring-boot:run -Dspring-boot.run.profiles=peer1
cd user-service && mvn spring-boot:run -Dspring-boot.run.profiles=h2
cd vehicle-rental-service && mvn spring-boot:run -Dspring-boot.run.profiles=h2,full   # full = Feign + RabbitMQ + Keycloak
cd payment-service && mvn spring-boot:run -Dspring-boot.run.profiles=h2
cd api-gateway && mvn spring-boot:run
```
RabbitMQ et Keycloak doivent tourner (`docker compose up rabbitmq keycloak -d`). Pour tester **sans** Keycloak : `SECURITY_ENABLED=false` (gateway et MS Location).
Le MS Location **sans** profil `full` fonctionne comme en validation 1 (autonome, aucun appel externe).

## 6. Activité Atelier 2 — équivalents Node.js / Python (réalisés)

Deux vrais microservices non-Java, enregistrés dans Eureka et exposant l'équivalent d'Actuator :

| | Spring Boot (référence) | `notification-service` — Node.js | `orchestrator-service` — Python |
|---|---|---|---|
| Bibliothèque Eureka | `spring-cloud-starter-netflix-eureka-client` | `eureka-js-client` | `py_eureka_client` |
| Framework | Spring MVC | Express | FastAPI |
| Endpoints de supervision | `/actuator/health, info, metrics, env, beans, mappings, loggers…` | `/actuator/health`, `/info`, `/metrics` (écrits à la main) | `/actuator/health`, `/info`, `/metrics` (écrits à la main) |
| Informations exposées | état + composants (db, disque), métriques JVM, config, beans | état (RabbitMQ, Eureka), uptime, mémoire, compteurs de notifications | état, uptime, mémoire max, compteurs d'appels / erreurs |
| Différence principale | livré prêt à l'emploi par un starter | rien d'automatique : il faut coder chaque endpoint (ou ajouter `express-actuator` / `prom-client`) | idem (ou `prometheus_client`) |
| Rôle métier | — | consomme `deposit.succeeded/failed` (RabbitMQ) → notifications | agrège réservation + caution via Eureka |

Port 8085 (Node) et 8086 (Python), routes Gateway `/api/notifications/**` et `/api/orchestrateur/**`. Ils démarrent même si Eureka ou RabbitMQ sont absents (reconnexion automatique pour RabbitMQ). Vérifié : démarrage et endpoints Actuator testés en local ; l'enregistrement Eureka et la consommation RabbitMQ restent à valider avec la stack complète.

## 6 bis. Tests Postman (Chapitre 6 et tous les autres)

Importer `postman/Tabaani.postman_collection.json` dans Postman, lancer `docker compose up --build -d`, puis **Runner** → exécuter la collection dans l'ordre (dossier 0 d'abord : il récupère les jetons Keycloak). 39 requêtes avec tests automatiques, un dossier par chapitre (REST, Eureka/Actuator, Gateway, Feign, RabbitMQ, Keycloak).

## 6 ter. Architecture, répartition, planning, Prosit 1

Voir `docs/ARCHITECTURE_REPARTITION_PLANNING.md` (diagramme `docs/diagrammes/architecture.png`).
Le Prosit 1 JobBoard (rapport + présentation) est un livrable déjà produit à part ; le lien avec ce projet est la section « Du monolithe aux microservices » de ce document.

## 7. Questions probables à l'oral

- **Pourquoi une Gateway ?** Un point d'entrée unique : routage `lb://`, authentification centralisée, Swagger agrégé, les MS ne sont pas exposés directement en production.
- **Pourquoi Feign pour le locataire mais RabbitMQ pour la caution ?** Le locataire doit être validé *avant* de répondre (synchrone, 400/503 immédiats) ; la caution est un traitement long qui ne doit pas bloquer ni coupler les deux services (asynchrone, **202**).
- **Pourquoi publier après le commit ?** Sinon un message pourrait annoncer une réservation annulée par rollback.
- **Pourquoi idempotence ?** RabbitMQ garantit « au moins une fois » : un message peut être livré deux fois.
- **Pourquoi `jwk-set-uri` et pas `issuer-uri` ?** Les jetons sont émis avec `http://localhost:8180` mais les conteneurs joignent Keycloak par `keycloak:8080` ; `jwk-set-uri` évite l'écart d'issuer.
- **Authentification vs autorisation ?** Gateway : le jeton est-il valide (authentification). MS : ce rôle a-t-il le droit (autorisation).
- **Pourquoi 2 instances du MS Location ?** Charge et tolérance aux pannes ; Eureka + Gateway répartissent (`instance-id` unique).
- **Limites connues :** pas de Config Server, pas de circuit breaker, pas d'outbox (un message peut se perdre si RabbitMQ tombe entre le commit et l'envoi) → pistes d'amélioration.

## 8. Avertissements

- Le code de cette livraison **n'a pas pu être compilé ni exécuté** dans l'environnement où il a été écrit (pas de Maven/Docker/accès Maven Central). Lancez `mvn -q package -DskipTests` dans chaque module puis `docker compose up --build` et corrigez les éventuelles erreurs avant de présenter.
- `vehicle-rental-service/src/main/resources/application.yml` contient un mot de passe MySQL par défaut ; avant de pousser sur GitHub, remplacez-le par une valeur vide ou une variable d'environnement.
- Selon la fiche, l'usage de l'IA est encouragé **à condition de pouvoir justifier chaque choix en soutenance** : relisez et testez chaque partie.
