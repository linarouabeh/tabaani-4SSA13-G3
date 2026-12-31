# Marketplace de matériel — microservice (port 8086)

Services réels : Voyages et sorties, Lieux et découverte, Paiements et forfaits, Réclamation,
Covoiturage, Location de voitures, et deux services partagés : Utilisateurs et Notification.

## Prérequis
MySQL (XAMPP), 2 Eureka (8761/8762), RabbitMQ (Erlang + RabbitMQ Server sous Windows, ou Docker).
Interface : http://localhost:15672 (guest/guest). Dépendance : `spring-boot-starter-rabbitmq` (pas starter-amqp).

Lancer : `./mvnw spring-boot:run`
Test sans les autres services : `java mock\MockServices.java` puis profil Spring `mock`.

## Fonctionnalités demandées
| Exigence | Fonction | Services |
|---|---|---|
| Sync, 1 service | POST /api/gears : publier une annonce (propriétaire vérifié, caution par défaut) | Utilisateurs |
| Sync, 1 service | POST /api/reservations/{id}/return : retour, retard, dégâts, règlement de la caution | Paiements et forfaits |
| Sync, 2+ services | POST /api/reservations : participant du voyage, dates dans le voyage, conflit, blocage paiement | Utilisateurs + Voyages + Paiements |
| Sync, 2+ services | GET /api/gears/recommendations?tripId=&userId= : matériel libre adapté au lieu du voyage | Utilisateurs + Voyages + Lieux |
| Async | `payment.*` : confirme ou annule la réservation, bloque les dates | Paiements et forfaits |
| Async | `trip.cancelled` : annule les locations du voyage, libère les dates | Voyages et sorties |
| Async | `claim.resolved` : règle la caution selon la décision (publie `gear.claim.requested` au retour litigieux) | Réclamation (+ Paiements) |

Contrats détaillés pour chaque camarade : `docs/CONTRATS-INTEGRATION.md`
Noms Eureka des services : `application.properties` (clients.*.name).

## Tests RabbitMQ (simuler les autres services)
Exchanges > esprit.events > Publish message, propriété `content_type` = `application/json` :
- clé `payment.completed` : `{"paymentId":101,"referenceType":"GEAR_RESERVATION","referenceId":1,"status":"COMPLETED"}`
- clé `trip.cancelled` : `{"tripId":1,"reason":"Météo"}`
- clé `claim.resolved` : `{"claimId":5,"referenceType":"GEAR_RESERVATION","referenceId":1,"decision":"OWNER","ownerAmount":30}`
  (après un retour avec `{"condition":"DAMAGED","openClaim":true,"description":"Déchirure"}`)


## Test entre plusieurs PC
1. Ouvrir `src/main/resources/application-lan.properties` et changer les 4 valeurs marquées « CHANGER ICI »
   (IP d'Eureka, ma propre IP, IP de RabbitMQ, utilisateur RabbitMQ).
2. Lancer avec le profil `lan` (IntelliJ : Edit Configurations > Active profiles = `lan`).
3. Vérifier : `GET http://localhost:8086/api/diagnostic/partners`
4. Importer `docs/Marketplace.postman_collection.json` dans Postman et suivre les dossiers 0 à 4.
Guide complet : document « Guide de test de communication ».
