# Contrats d'intégration — Marketplace de matériel (port 8086, Eureka : MARKETPLACE)

Services réels du projet : Voyages et sorties, Lieux et découverte, Paiements et forfaits, Réclamation,
Covoiturage, Location de voitures, et deux services partagés : Utilisateurs et Notification.

Deux façons de communiquer :
- **Synchrone (HTTP)** : Marketplace appelle un autre service par son **nom Eureka** (Feign). Pas de localhost:port dans le code.
  Les noms Eureka se changent dans `application.properties` : `clients.users.name`, `clients.trips.name`,
  `clients.places.name`, `clients.payments.name` (à copier depuis http://localhost:8761, colonne Application).
- **Asynchrone (RabbitMQ)** : exchange topic **`esprit.events`**, messages **JSON**, propriété `content_type = application/json`.
  Fonctionne avec n'importe quelle technologie.

---------------------------------------------------------------------------
## Utilisateurs (service partagé)
Marketplace appelle : `GET /api/users/{id}` -> 200 + JSON, 404 si inconnu
```json
{ "id": 1, "firstName": "Ali", "lastName": "Ben", "email": "a@esprit.tn",
  "role": "STUDENT", "status": "ACTIVE", "studentVerified": true }
```
- `status` BANNED ou SUSPENDED : refusé. `studentVerified = false` : publication d'annonce refusée.
- S'il n'est pas dans Eureka : `clients.users.url=http://IP:PORT`.

## Voyages et sorties
Marketplace appelle : `GET /api/trips/{id}`
```json
{ "id": 1, "title": "Sortie Zaghouan", "startDate": "2026-12-18", "endDate": "2026-12-30",
  "placeId": 1, "status": "PLANNED", "participantIds": [1, 2, 3] }
```
Règles : voyage non CANCELLED, locataire dans `participantIds`, location comprise dans les dates.

Voyages publie (async) quand un voyage est annulé — routing key `trip.cancelled` :
```json
{ "tripId": 1, "reason": "Météo" }
```
Marketplace annule alors toutes les réservations du voyage et libère les dates.

## Lieux et découverte
Marketplace appelle : `GET /api/places/{id}`
```json
{ "id": 1, "name": "Jebel Zaghouan", "category": "Randonnée", "city": "Zaghouan" }
```
`category` sert à recommander le matériel (randonnée -> tente, sac ; plage -> nautique...).

## Paiements et forfaits
Marketplace appelle (sync) :
1. `POST /api/payments/hold`
```json
{ "userId": 2, "referenceType": "GEAR_RESERVATION", "referenceId": 15, "amount": 150.0, "description": "Location : Tente" }
```
réponse : `{ "id": 101, "status": "PENDING" }` (ou "COMPLETED" si débité tout de suite)

2. `POST /api/payments/{paymentId}/deposit` (règlement de la caution)
```json
{ "refundAmount": 40.0, "captureAmount": 10.0, "reason": "Retour DAMAGED, retard 0 j" }
```

Paiements publie (async) — routing keys `payment.completed` / `payment.failed` :
```json
{ "paymentId": 101, "referenceType": "GEAR_RESERVATION", "referenceId": 15, "status": "COMPLETED" }
```
IMPORTANT : `referenceType` doit être `GEAR_RESERVATION`, sinon Marketplace ignore le message
(les paiements voiture / covoiturage ont d'autres referenceType).

Paiements peut aussi écouter `gear.reservation.cancelled` pour rembourser, et `gear.reservation.returned`
pour verser la somme au propriétaire.

## Réclamation
Marketplace publie (async) quand le matériel est rendu abîmé/perdu et que le propriétaire conteste
— routing key `gear.claim.requested` :
```json
{ "reservationId": 15, "gearId": 1, "gearName": "Tente 4 places", "ownerId": 1, "renterId": 2, "tripId": 1,
  "claimType": "DAMAGED", "description": "Déchirure", "depositAmount": 60.0, "estimatedAmount": 25.0, "lateDays": 0 }
```
Réclamation crée la réclamation, puis publie la décision — routing key `claim.resolved` :
```json
{ "claimId": 5, "referenceType": "GEAR_RESERVATION", "referenceId": 15, "decision": "OWNER", "ownerAmount": 30.0 }
```
`ownerAmount` = part de la caution accordée au propriétaire (0 = tout rendu au locataire).
Marketplace règle alors la caution via Paiements. Réclamation peut aussi appeler `GET /api/reservations/{id}`
sur Marketplace pour vérifier la réservation.

## Covoiturage / Location de voitures (idées, pas encore codé)
Proposer un trajet avec places libres ou un véhicule pour transporter du matériel volumineux (voir le PDF).

## Notification (service partagé)
Marketplace publie (async) sur `esprit.events` — routing keys `gear.reservation.created | confirmed | cancelled | returned | settled`
```json
{ "reservationId": 15, "gearId": 1, "gearName": "Tente 4 places", "ownerId": 1, "renterId": 2, "tripId": 1,
  "status": "CONFIRMED", "startDate": "2026-12-20", "endDate": "2026-12-23", "reason": null }
```
Notification crée une queue liée à `gear.reservation.*` et envoie un message au locataire (`renterId`) et/ou au propriétaire (`ownerId`) :
- `created` : « votre demande de location est enregistrée » (locataire), « nouvelle demande » (propriétaire)
- `confirmed` : « paiement reçu, réservation confirmée » (les deux)
- `cancelled` : « réservation annulée » (champ `reason` : PAYMENT_FAILED, TRIP_CANCELLED...)
- `returned` : « matériel retourné » (propriétaire)
- `settled` : « caution réglée » (locataire)

## API Gateway
```yaml
spring:
  cloud:
    gateway:
      server:
        webflux:
          routes:
            - id: marketplace
              uri: lb://MARKETPLACE
              predicates:
                - Path=/api/gears/**,/api/categories/**,/api/reservations/**
```
(si la clé `server.webflux` n'est pas reconnue : `spring.cloud.gateway.routes`)
