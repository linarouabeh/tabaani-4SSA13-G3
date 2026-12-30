#!/usr/bin/env bash
# Scénario de démo (Git Bash / Linux / macOS). MS lancé sur le port 8082.
B=${1:-http://localhost:8082}
j='Content-Type: application/json'
echo "--- 1. Création véhicule (201)";  curl -s -i -X POST $B/api/vehicules -H "$j" -d '{"make":"Kia","model":"Picanto","registrationNumber":"301 TUN 1111","bodyType":"Citadine","seatingCapacity":4,"transmissionType":"MANUELLE","fuelType":"ESSENCE","city":"Tunis","pricePerDay":80,"depositAmount":250,"ownerId":1}' | head -n 12
echo; echo "--- 2. Doublon immatriculation (409)"; curl -s -o /dev/null -w "%{http_code}\n" -X POST $B/api/vehicules -H "$j" -d '{"make":"Kia","model":"Picanto","registrationNumber":"301 TUN 1111","seatingCapacity":4,"city":"Tunis","pricePerDay":80,"ownerId":1}'
echo "--- 3. Champ vide (400)";        curl -s -o /dev/null -w "%{http_code}\n" -X POST $B/api/vehicules -H "$j" -d '{"make":"","model":"x"}'
echo "--- 4. Inconnu (404)";           curl -s -o /dev/null -w "%{http_code}\n" $B/api/vehicules/9999
echo "--- 5. Recherche ville";         curl -s "$B/api/vehicules?city=Tunis"; echo
echo "--- 6. Réservation (202)";       curl -s -X POST $B/api/locations -H "$j" -d '{"vehicleId":1,"customerId":5,"pickupDateTime":"2026-12-10T09:00:00","returnDateTime":"2026-12-13T09:00:00"}'; echo
echo "--- 7. Chevauchement (409)";     curl -s -o /dev/null -w "%{http_code}\n" -X POST $B/api/locations -H "$j" -d '{"vehicleId":1,"customerId":6,"pickupDateTime":"2026-12-11T09:00:00","returnDateTime":"2026-12-12T09:00:00"}'
echo "--- 8. Confirmation caution";    curl -s -X PATCH $B/api/locations/1/confirmation; echo
echo "--- 9. Check-in / Check-out"
curl -s -X POST $B/api/locations/1/inspections -H "$j" -d '{"inspectionType":"CHECK_IN","odometerReading":12000,"inspectionResult":"CONFORME"}'; echo
curl -s -X POST $B/api/locations/1/inspections -H "$j" -d '{"inspectionType":"CHECK_OUT","odometerReading":12450,"inspectionResult":"CONFORME"}'; echo
echo "--- 10. Annuler réservation terminée (409)"; curl -s -o /dev/null -w "%{http_code}\n" -X PATCH $B/api/locations/1/annulation
echo "--- Actuator"; curl -s $B/actuator/health; echo
