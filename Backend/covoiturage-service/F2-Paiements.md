# F2 — Confirmation par paiement

## Préparation PostgreSQL

Le projet utilise déjà Hibernate en mode update. Sur une base existante, vérifier après démarrage que les deux colonnes sont nullables et que paiement_id possède un index unique.

```sql
SELECT column_name, data_type, is_nullable FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'reservations_trajet'
AND column_name IN ('montant_attendu', 'paiement_id');

SELECT indexdef FROM pg_indexes WHERE schemaname = current_schema()
AND tablename = 'reservations_trajet' AND indexdef ILIKE '%paiement_id%';
```

Les anciennes lignes conservent NULL. Ne pas déduire un tarif historique du prix actuel. Une réservation en attente sans tarif nécessite une régularisation documentée ou une nouvelle réservation après annulation.

## Essai Swagger en environnement de test

1. Démarrer PostgreSQL, RabbitMQ, Eureka, ms6-paiements (8086) et covoiturage-service (8082). Vérifier l'enregistrement Eureka des deux services. Ouvrir http://localhost:8082/swagger-ui/index.html et sélectionner Accès direct. Utiliser Try it out puis Execute.
2. Dans GET /api/trajets, choisir un trajet PROGRAMME futur à prix positif avec une place libre. Relever son identifiant, son prix et ses places. Les exemples supposent le trajet 10 à 25 TND.
3. Dans POST /api/reservations envoyer le corps suivant avec des identifiants adaptés. Attendre 201, EN_ATTENTE et montantAttendu égal au tarif. Relever l'id retourné, ici 20. Relire le trajet pour vérifier que la place est toujours libre.

```json
{"trajet":{"id":10},"passagerId":100}
```

4. Essayer PUT /api/reservations/20 avec {"statut":"CONFIRMEE"}. Attendre 409. Utiliser le parcours de paiement de test convenu avec Paiements. Vérifier dans GET /api/payments/5 sur Paiements que la réponse correspond à la réservation créée.

```json
{"id":5,"tripId":10,"reservationId":20,"payerId":100,"amount":25.00,"currency":"TND","status":"COMPLETED"}
```

5. Dans POST /api/reservations/{id}/confirmer-paiement saisir 20 pour id et {"paiementId":5} dans le corps. Attendre 200, CONFIRMEE et paiementId égal à 5. Relire le trajet par GET /api/trajets/10. Il doit être COMPLET avec zéro place.
6. Vérifier DISPONIBILITE_MODIFIEE pour ce trajet dans trajet.evenements.v1 ou chez le consommateur. Le relais retire la ligne de trajet_outbox après acquittement. Rejouer exactement le même POST. Attendre 200, aucune nouvelle écriture d'événement et toujours zéro place.
7. Sur une autre réservation en attente, essayer un paiement inexistant (404), non finalisé, déjà utilisé ou incohérent (409). Arrêter Paiements et attendre la mise à jour Eureka pour vérifier le 503. À chaque refus, relire la réservation et les places, puis vérifier l'absence de nouvel événement de disponibilité.
8. DELETE sur la réservation payée doit restituer une seule place et conserver une ligne ANNULEE avec le paiement. Cette opération ne déclenche aucun remboursement.

## Coordination

Valider que tripId désigne bien Trajet.id, payerId correspond à passagerId et reservationId est l'identifiant local. Les champs reservationId et currency doivent être fournis pour réussir. Confirmer la précision monétaire (prix local à deux décimales), les éventuels droits d'accès et la gestion des remboursements si le trajet devient indisponible entre paiement et confirmation. Aucune place n'est bloquée en attente.
