# Tabaani A1 — Contrat des offres de covoiturage

Le service lieux-decouverte-service écoute `trajet.evenements.v1` sur le même broker
et le même virtual host que covoiturage-service. En local, le port AMQP est 5672
et le virtual host par défaut est `/`. Sur deux machines, chaque localhost désigne
sa propre machine. Utiliser un broker partagé avec des comptes autorisés.

Déclarer la file durable, non exclusive, sans suppression automatique. Le producteur
utilise l’exchange par défaut et le nom de la file comme clé de routage. Le corps
est un objet JSON UTF-8, avec le type MIME `application/json`. La file historique
`trajetQueue` reste réservée aux messages texte de l’atelier.

## Exemple de création

```json
{
  "eventId": "6ade0080-c820-49de-ad51-bf5da13ec9d2",
  "eventType": "TRAJET_CREE",
  "trajetId": 42,
  "depart": "Tunis",
  "destination": "Tabarka",
  "dateDepart": "2027-06-15T08:00:00",
  "dateArriveeEstimee": "2027-06-15T11:00:00",
  "placesDisponibles": 1,
  "prixParPlace": 25.00,
  "statut": "PROGRAMME",
  "offreDisponible": true,
  "motifIndisponibilite": null,
  "dateEvenement": "2026-12-23T19:45:00.123Z",
  "versionContrat": 1,
  "version": 127
}
```

Les horaires sont des dates locales ISO sans décalage. Les deux services doivent
partager la convention horaire du projet (Tunisie). La date de l’événement est un
instant UTC, avec une précision fractionnaire variable. L’arrivée peut être nulle.

## Traitement conseillé

1. Vérifier `versionContrat = 1` et désérialiser dans un DTO local. Aucun nom de
   classe Java du producteur n’est requis.
2. Dans une transaction, comparer la version à la dernière version enregistrée
   pour ce trajet. Ignorer les versions inférieures ou égales et les doublons
   d’eventId. La version provient de l’identité globale de l’outbox et peut sauter
   des valeurs. Ne jamais comparer deux trajets différents.
3. Chaque événement décrit l’état complet. Pour `TRAJET_CREE`, `TRAJET_MODIFIE`
   et `DISPONIBILITE_MODIFIEE`, remplacer les données locales, sans additionner
   ni soustraire de places. Afficher uniquement une offre disponible dont le
   départ reste futur, compatible avec les villes et les horaires de la sortie.
4. Masquer toute offre indisponible. Pour `TRAJET_ANNULE` et `TRAJET_SUPPRIME`,
   conserver la dernière version même après retrait pour éviter de réafficher
   une ancienne offre. Une suppression conserve le dernier statut métier.
5. Acquitter après validation en base. Prévoir une reprise des erreurs temporaires
   et isoler les messages invalides pour éviter une boucle de remise en file.

Les statuts sont `PROGRAMME`, `COMPLET`, `ANNULE` et `TERMINE`. Le motif est nul
si disponible, sinon il vaut `COMPLET`, `ANNULE`, `TERMINE`, `SUPPRIME`,
`DEPART_PASSE` ou `ARRIVEE_INCONNUE`. Le passage du temps seul ne produit pas
d’événement. Les trajets préexistants ne sont pas rejoués automatiquement.
