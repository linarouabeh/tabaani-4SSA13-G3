# Guide de validation — Mohamed Gharsa (Location de voitures)

## 0. Checklist du sujet (ce qui est fait / ce qu'il reste)
| Exigence | État |
|---|---|
| Eureka Server Spring Boot fonctionnel | Fait (`eureka-server/`) |
| MS Location de voitures (entités, associations, CRUD) | Fait (`vehicle-rental-service/`) |
| Tous les MS clients Eureka | Fait pour mon MS ; **chaque membre** ajoute `eureka-client` + `defaultZone` à 2 URL (copier mon `application.yml`) |
| MS commun (techno différente) | **Équipe** : Orchestrateur (Python/Node) à créer et enregistrer (py_eureka_client / eureka-js-client) |
| Tous les services visibles ensemble dans le dashboard | **Équipe** : à vérifier le jour J |
| 2 instances des 2 MS les plus sollicités | Mon MS : 8082 + 8083 (fait). 2e MS : à choisir en équipe (ex. Voyages) |
| 2 instances Eureka (8761/8762) | Fait (profils `peer1`/`peer2`) |
| Captures dashboard dans README + Blackboard | **À faire sur ta machine** (voir §4) |
| Projet sur GitHub, noms des membres dans README | README prêt ; à pousser |
| Actuator + endpoints exposés | Fait (MS + Eureka) |
| Captures des endpoints actuator | **À faire sur ta machine** (voir §4) |

## 1. Ce que couvre mon MS (grille du sujet)
| Exigence | Où |
|---|---|
| MS avec entités + associations | `Vehicle` 1-N `VehicleAvailability`, `Vehicle` 1-N `RentalReservation`, `RentalReservation` 1-N `VehicleInspection` |
| Au moins un CRUD fonctionnel | `/api/vehicules` (GET liste, GET id, POST, PUT, DELETE, PATCH status) |
| Client Eureka | `spring-cloud-starter-netflix-eureka-client` + `eureka.client.service-url.defaultZone` (2 Eureka) |
| 2 instances du MS | ports 8082 et 8083 (profil `instance2`), `instance-id` unique |
| Actuator | `application.yml` → `management.endpoints.web.exposure.include` |
| Base dédiée | MySQL `vehicle_rental_db` (créée automatiquement) |

Règles métier en plus : pas de chevauchement de réservations (409), période bloquée par le propriétaire (409),
cycle de vie EN_ATTENTE_CAUTION → CONFIRMEE → EN_COURS → TERMINEE / ANNULEE, erreurs en Problem Details (RFC 9457).

## 2. Ordre de démarrage
1. MySQL (XAMPP ou `docker compose -f docker-compose.mysql.yml up -d`, ou profil `h2` sans MySQL)  2. Eureka peer1  3. Eureka peer2  4. MS port 8082  5. MS port 8083 (`instance2`)
Dashboard : http://localhost:8761 et http://localhost:8762 → `VEHICLE-RENTAL-SERVICE` avec 2 instances
(`...:8082` et `...:8083`), et dans « DS Replicas » l'autre Eureka.

## 3. Scénario de test (Swagger ou curl)
```bash
# Créer un véhicule -> 201 + Location
curl -i -X POST http://localhost:8082/api/vehicules -H "Content-Type: application/json" -d '{
 "make":"Kia","model":"Picanto","registrationNumber":"301 TUN 1111","bodyType":"Citadine",
 "seatingCapacity":4,"transmissionType":"MANUELLE","fuelType":"ESSENCE","city":"Tunis",
 "pricePerDay":80,"depositAmount":250,"ownerId":1}'

# Lister / chercher
curl "http://localhost:8082/api/vehicules?city=Tunis"
curl "http://localhost:8082/api/vehicules?from=2026-12-10T09:00:00&to=2026-12-13T09:00:00"

# Réserver -> 202, total = 3 jours x prix
curl -i -X POST http://localhost:8082/api/locations -H "Content-Type: application/json" -d '{
 "vehicleId":1,"customerId":5,"pickupDateTime":"2026-12-10T09:00:00","returnDateTime":"2026-12-13T09:00:00"}'

# Même période -> 409 Conflict
# Confirmer la caution, check-in, check-out
curl -X PATCH http://localhost:8082/api/locations/1/confirmation
curl -X POST http://localhost:8082/api/locations/1/inspections -H "Content-Type: application/json" \
 -d '{"inspectionType":"CHECK_IN","odometerReading":12000,"inspectionResult":"CONFORME"}'
curl -X POST http://localhost:8082/api/locations/1/inspections -H "Content-Type: application/json" \
 -d '{"inspectionType":"CHECK_OUT","odometerReading":12450,"inspectionResult":"CONFORME"}'

# Annuler une réservation terminée -> 409 ; supprimer un véhicule avec réservation active -> 409
```
Erreurs à montrer : 400 (champ vide), 404 (`GET /api/vehicules/999`), 409 (chevauchement).

## 4. Captures à faire (à mettre dans le README et sur Blackboard)
1. Dashboard Eureka 8761 **et** 8762 (tous les MS, 2 instances de chaque MS les plus sollicités).
2. `http://localhost:8082/actuator/health` (status UP, db, diskSpace) — idem 8083.
3. `/actuator/info`, `/actuator/metrics`, `/actuator/metrics/jvm.memory.used`, `/actuator/mappings`, `/actuator/env`.
4. Swagger UI du MS.

## 5. Questions probables à l'oral (pas de lecture de diapos)
- **Pourquoi Eureka ?** Les adresses changent ; les services s'enregistrent par nom et les clients résolvent via `lb://VEHICLE-RENTAL-SERVICE`.
- **Pourquoi 2 Eureka ?** Pas de point de défaillance unique : chacun réplique le registre de l'autre ; le client a les 2 URL.
- **Pourquoi 2 instances du MS ?** Répartition de charge et tolérance aux pannes ; `instance-id` unique sinon la 2e écrase la 1re.
- **Heartbeat / expiration ?** 30 s de heartbeat par défaut, retrait après ~90 s sans signal ; mode auto-préservation.
- **Actuator ?** `health` (UP/DOWN + composants), `metrics`, `info`... c'est ce qu'Eureka/orchestrateurs peuvent sonder.
- **Pourquoi `ownerId`/`customerId` sans FK ?** Une base par service ; ce sont des références logiques vers le MS Utilisateurs.
- **Pourquoi 202 sur la réservation ?** Elle reste en attente de la caution traitée de façon asynchrone par Paiements (saga).
- **409 vs 400 ?** Requête valide mais en conflit avec l'état (chevauchement) vs requête mal formée.

## 6. Suite (hors validation 1)
OpenFeign vers Utilisateurs (vérifier le locataire, circuit breaker Resilience4j → 503), RabbitMQ
(`VehicleDepositRequested/Succeeded/Failed`, `VehicleBookingConfirmed`, saga `ReserveVehicle` / `CancelVehicleReservation`),
passage derrière l'API Gateway et Keycloak, config via Config Server.

## 7. Speech oral (≈ 1 min, sans lire) — repères à dérouler de mémoire
1. **Rôle** : mon MS gère le catalogue de véhicules, leurs disponibilités, les réservations et les états des lieux.
2. **Modèle** : Vehicle → disponibilités, Vehicle → réservations, réservation → inspections (check-in / check-out).
3. **Règles clés** : aucun chevauchement de réservations (409), cycle de vie de la réservation, caution gérée par Paiements (202 = en attente).
4. **Architecture** : je m'enregistre dans Eureka (2 instances Eureka, 2 instances du MS sur 8082/8083) ; Actuator expose health et metrics.
5. **Démo** : dashboard Eureka → 2 instances → `/actuator/health` → une réservation puis le même créneau en 409.
