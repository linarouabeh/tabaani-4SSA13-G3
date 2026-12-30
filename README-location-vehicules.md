# Microservice Location de voitures

Responsable : **Mohamed Gharsa** — `Backend/vehicle-rental-service` (Spring Boot 4, Java 17, PostgreSQL, port 8082).

## Lancement local
1. Créer la base PostgreSQL `tabaani_location`.
2. Définir `DB_PASSWORD`, démarrer Eureka, Keycloak et la Gateway.
3. `cd Backend/vehicle-rental-service && ./mvnw spring-boot:run`

Docker : `docker compose -f docker-compose.lieux.yml -f docker-compose.location.yml up -d --build`
(reconstruire aussi les images `gateway-service` et `frontend` avec ce code).

## Keycloak (à faire si le realm `tabaani` existe déjà)
Le fichier `killercoda/realm/tabaani-realm.json` est à jour, mais un realm existant n'est pas réimporté.
- Créer le client `vehicle-rental-service` avec les rôles `user`, `admin`, `proprietaire`, `agent`.
- Sur `tabaani-frontend` et `gateway-service` : ajouter un mapper d'audience `vehicle-rental-service`
  et un mapper de rôles client vers `resource_access.vehicle-rental-service.roles`.
- Attribuer les rôles aux utilisateurs.

## API (via la Gateway : préfixe `/location`)
| Méthode | Chemin | Accès |
|---|---|---|
| GET | `/api/vehicules`, `/{id}`, `/{id}/devis?from&to` | public (appelé par Lieux) |
| POST, PUT, PATCH, DELETE | `/api/vehicules/**` | proprietaire (ses véhicules), admin |
| GET, POST | `/api/locations` | user, agent, admin |
| PATCH | `/api/locations/{id}/annulation` | titulaire, admin |
| PATCH | `/api/locations/{id}/confirmation` | agent, admin |
| POST | `/api/locations/{id}/inspections`, `/prise-en-charge` | agent, admin |

## Autres services
| Service | Dossier | Port | Via la Gateway | Base |
|---|---|---|---|---|
| Cautions | `Backend/payment-service` | 8084 | `/cautions` | `tabaani_cautions` |
| Notifications (Node.js) | `Backend/notification-service` | 8085 | `/notifications` | `tabaani_notifications` |
| Orchestrateur (Python) | `Backend/orchestrator-service` | 8086 | `/orchestrateur` | — |

`/paiements` reste réservé au service `MS6-PAIEMENTS` du groupe.

## Gestion des utilisateurs : Keycloak uniquement
- Comptes et rôles se gèrent dans la console Keycloak ; il n'y a plus de `user-service`.
- Les quatre services utilisent les rôles du client `vehicle-rental-service`.
- Créer le client confidentiel `tabaani-notification` (comptes de service activés), lui donner le rôle
  `service` de `vehicle-rental-service`, les mêmes mappers que le frontend, puis copier son secret dans
  `NOTIFICATION_CLIENT_SECRET`.

## Caution
Réservation → `deposit.requested` → caution simulée (refusée au-delà de 2000) → réservation confirmée ou annulée.
Variables Docker : `DB_PASSWORD`, `RABBITMQ_PASSWORD`, `NOTIFICATION_CLIENT_SECRET`. RabbitMQ (`rabbitmq`, utilisateur `tabaani`) doit être démarré.

## Changements par rapport à la version autonome
- MySQL remplacé par PostgreSQL ; Spring Boot 3.5 par 4.0.
- L'identifiant d'un utilisateur est le `sub` Keycloak.
