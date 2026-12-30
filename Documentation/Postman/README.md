# Tests API - Lieux et Decouverte

## Prerequis

- Application Tabaani demarree avec Docker Compose
- Gateway : http://localhost:8988
- Keycloak : http://localhost:8099
- Realm : tabaani

## Configuration Postman

Importer Tabaani-Lieux.postman_collection.json.

Creer les secrets suivants dans Postman Local Vault :

- tabaani-client-secret
- tabaani-admin-password
- tabaani-user-password

Activer le support du Vault dans les scripts pour cette collection de confiance.

Les tokens ADMIN et USER sont generes automatiquement
par les deux premieres requetes.

## Tests fonctionnels

Executer la collection avec le Collection Runner local.

- Authentification ADMIN : 200
- Authentification USER : 200
- Lieu inexistant : 404 Problem Details
- Consultation ADMIN : 200
- Consultation USER : 200
- Suppression par USER : 403
- Requete sans JWT : 401

## Resultats du 30/12/2026

- 7 requetes
- 10 tests reussis sur 10
- 0 echec
- 0 erreur

Validation effectuee avec Postman Desktop en local.

Ne jamais publier les valeurs des secrets ou des JWT sur GitHub.
