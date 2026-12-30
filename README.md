
# Tabaani — Gestion des locations de voitures (AWD MT-41, Esprit 4SSA13)

Architecture microservices : **Eureka** · **API Gateway** · **Location de voitures** (×2) · **Utilisateurs** · **Paiements** · **Notifications (Node.js)** · **Orchestrateur (Python)** · OpenFeign · RabbitMQ · Keycloak · Docker Compose.

Responsable du microservice Location de voitures : **Mohamed Gharsa**.

➡ Architecture, correspondance avec la fiche module, rôles, démarrage et tests : **[docs/GUIDE_PROJET_COMPLET.md](docs/GUIDE_PROJET_COMPLET.md)**

➡ Architecture, répartition, planning : [docs/ARCHITECTURE_REPARTITION_PLANNING.md](docs/ARCHITECTURE_REPARTITION_PLANNING.md)

➡ Tests : collection Postman dans `postman/`

➡ Guide de la validation 1 (Eureka + Actuator) : [docs/GUIDE_VALIDATION.md](docs/GUIDE_VALIDATION.md)

```bash
docker compose up --build -d && ./scripts/smoke-test-full.sh
```

## Mise à jour : sécurité, Notification v2 et Docker

Cette section remplace les indications plus anciennes en cas de différence.

### Démarrage Docker

1. `cp .env.example .env` puis changer les valeurs.
2. `docker compose config && docker compose up -d --build`
3. Frontend http://localhost:3000 · Gateway http://localhost:8090 · Swagger http://localhost:8090/swagger-ui.html · Keycloak :8180 · Eureka :8761 et :8762 · RabbitMQ :15672

Les ports des microservices et de MySQL ne sont plus publiés : tout passe par la Gateway (8090, car 8080 est pris par Oracle).

Un volume MySQL existant garde son ancien mot de passe root.

### Lancement local (sans Docker)

- Définir `DB_PASSWORD` (le mot de passe par défaut a été retiré du code).
- Notification : `DB_USERNAME`, `DB_PASSWORD`, `NOTIFICATION_CLIENT_SECRET`, puis `npm ci && npm start`.
- Keycloak : démarrer avec `NOTIFICATION_CLIENT_SECRET` défini et réimporter le realm.
- RabbitMQ : la file `notification.deposit-results` n'est plus utilisée ; la supprimer.

### Notification (`/api/notifications`)

`GET /` (page, size, status, type, userId) · `GET /unread-count` · `GET /{id}` · `POST /` (ADMIN) · `PUT /{id}` (ADMIN) · `PATCH /{id}/read` · `DELETE /{id}`

Événements : deposit.requested/succeeded/failed/refunded, reservation.confirmed/cancelled, rental.started/completed.

Erreur temporaire : file `notification.events.retry` (30 essais, 10 s). Erreur définitive : `notification.events.dlq`.

Le canal EMAIL existe dans le modèle mais aucun e-mail n'est envoyé.

Tests : `cd notification-service && npm test` (MySQL avec utilisateur `it`/`it`, RabbitMQ local ; base `notif_it` ; files de notification supprimées : environnement de test uniquement).

### Publication Docker Hub (à faire)

```bash
docker login
docker compose build
docker compose push eureka-server-1 user-service payment-service vehicle-rental-1 notification-service orchestrator-service api-gateway frontend
```

Ne jamais committer `.env`. L'ancien mot de passe MySQL reste dans l'historique Git s'il a été poussé : le changer.

### Captures à réaliser (docs/screenshots/)

Eureka, Gateway, Swagger de chaque service, Keycloak (realm, clients, rôles, jeton), RabbitMQ, table notifications, CRUD Postman, appels sync/async, conteneurs, volumes, frontend, tests 401/403.

## Team

- Lina Rouabeh
- Ibtissem Sghaier
- Salmen Torkhani
- Mohamed Gharsa
- Yassine Belhout
- Anis Othmani
