#!/usr/bin/env bash
# Scénario de bout en bout via la Gateway (docker compose up --build -d). Nécessite curl + jq.
# Démontre : Keycloak (JWT) -> Gateway -> Eureka -> OpenFeign -> RabbitMQ (caution) -> confirmation automatique.
GW=${GW:-http://localhost:8090}
KC=${KC:-http://localhost:8180}
j='Content-Type: application/json'

token() { # $1 user  $2 password
  curl -s -X POST "$KC/realms/tabaani/protocol/openid-connect/token" \
    -d grant_type=password -d client_id=tabaani-frontend -d username="$1" -d password="$2" | jq -r .access_token
}
code() { curl -s -o /dev/null -w "%{http_code}" "$@"; }

CLIENT=$(token client client123); AGENT=$(token agent agent123); PROPRIO=$(token proprio proprio123)

echo "--- 1. Sans jeton (401)";                       code $GW/api/vehicules
echo "--- 2. Client : lister les véhicules (200)";    code $GW/api/vehicules -H "Authorization: Bearer $CLIENT"
echo "--- 3. Client : créer un véhicule (403)";       code -X POST $GW/api/vehicules -H "Authorization: Bearer $CLIENT" -H "$j" -d '{}'
echo "--- 4. Propriétaire : créer un véhicule (201)"
curl -s -X POST $GW/api/vehicules -H "Authorization: Bearer $PROPRIO" -H "$j" -d '{"make":"Kia","model":"Picanto","registrationNumber":"301 TUN 1111","bodyType":"Citadine","seatingCapacity":4,"transmissionType":"MANUELLE","fuelType":"ESSENCE","city":"Tunis","pricePerDay":80,"depositAmount":250,"ownerId":1}' | jq -c .
echo "--- 5. Réservation avec locataire inconnu (400, Feign -> USER-SERVICE 404)"
code -X POST $GW/api/locations -H "Authorization: Bearer $CLIENT" -H "$j" -d '{"vehicleId":1,"customerId":999,"pickupDateTime":"2027-03-10T09:00:00","returnDateTime":"2027-03-13T09:00:00"}'
echo "--- 6. Réservation valide (202, EN_ATTENTE_CAUTION)"
R=$(curl -s -X POST $GW/api/locations -H "Authorization: Bearer $CLIENT" -H "$j" -d '{"vehicleId":1,"customerId":5,"pickupDateTime":"2027-03-10T09:00:00","returnDateTime":"2027-03-13T09:00:00"}'); echo "$R" | jq -c .
ID=$(echo "$R" | jq -r .id)
sleep 3
echo "--- 7. Après RabbitMQ : la réservation doit être CONFIRMEE (caution prélevée par PAYMENT-SERVICE)"
curl -s $GW/api/locations/$ID -H "Authorization: Bearer $CLIENT" | jq -c .
curl -s $GW/api/paiements/reservation/$ID -H "Authorization: Bearer $AGENT" | jq -c .
echo "--- 8. Caution refusée (> 2000) -> réservation ANNULEE"
curl -s -X POST $GW/api/vehicules -H "Authorization: Bearer $PROPRIO" -H "$j" -d '{"make":"Audi","model":"Q8","registrationNumber":"900 TUN 1","seatingCapacity":5,"city":"Tunis","pricePerDay":400,"depositAmount":5000,"ownerId":1}' | jq -c .
R2=$(curl -s -X POST $GW/api/locations -H "Authorization: Bearer $CLIENT" -H "$j" -d '{"vehicleId":5,"customerId":5,"pickupDateTime":"2027-04-10T09:00:00","returnDateTime":"2027-04-12T09:00:00"}'); ID2=$(echo "$R2" | jq -r .id)
sleep 3; curl -s $GW/api/locations/$ID2 -H "Authorization: Bearer $CLIENT" | jq -c .
echo "--- 9. Check-in par un client (403) puis par l'agent (201)"
code -X POST $GW/api/locations/$ID/inspections -H "Authorization: Bearer $CLIENT" -H "$j" -d '{"inspectionType":"CHECK_IN","odometerReading":12000,"inspectionResult":"CONFORME"}'
curl -s -X POST $GW/api/locations/$ID/inspections -H "Authorization: Bearer $AGENT" -H "$j" -d '{"inspectionType":"CHECK_IN","odometerReading":12000,"inspectionResult":"CONFORME"}' | jq -c .
