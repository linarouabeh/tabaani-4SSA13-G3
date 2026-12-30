# Reclamation service

Microservice Spring Boot de gestion des réclamations, avec PostgreSQL, Eureka,
OpenFeign et publication d'événements RabbitMQ.

## Règles métier

- Le titre et la description sont obligatoires (200 et 5 000 caractères maximum).
- L'identifiant et la date de création sont générés par le service.
- Une réclamation peut être liée à un voyage ou à un paiement ; le type et
  l'identifiant de la référence sont obligatoires ensemble.
- L'interface filtre l'historique selon le profil de démonstration sélectionné.
- Une modification change le titre et la description sans réassigner le
  propriétaire, la catégorie ou la référence. Un statut transmis à l'API est
  conservé et déclenche un événement RabbitMQ s'il change.
- Une suppression introuvable répond `404`; une suppression réussie répond `204`.

## Lancement isolé avec Docker

Depuis ce dossier :

```powershell
docker compose up --build
```

Compose démarre le service et sa base PostgreSQL dédiée. Eureka et RabbitMQ
restent des dépendances externes : leurs adresses doivent être accessibles
depuis le conteneur. Les valeurs par défaut supposent qu'ils tournent sur la
machine hôte. Pour un réseau Docker partagé, définir `EUREKA_DEFAULT_ZONE` et
`RABBITMQ_HOST` dans l'environnement avant le lancement. Le mot de passe
PostgreSQL par défaut est réservé au développement local ; le remplacer par
`DB_PASSWORD` dans tout environnement partagé.

La base persiste dans le volume `reclamation-data`. L'API est exposée sur le
port `8086`; Swagger UI est disponible sur `/swagger-ui.html` et la spécification
OpenAPI sur `/v3/api-docs`. Via la Gateway, le Swagger central s'ouvre sur
`/swagger-ui.html` et charge la spécification depuis `/reclamations/v3/api-docs`.
Le service valide également le JWT Bearer et lit
les rôles `ADMIN`/`USER` du client Keycloak `lieux-decouverte-service` :
les deux rôles peuvent consulter/créer, seul `ADMIN` peut modifier/supprimer.
Swagger et le health check restent publics.

Ce Compose est volontairement limité à ce microservice et sa base. Il ne remplace
pas le Compose global demandé pour le déploiement de l'ensemble du projet.

## Intégration continue

Le workflow `.github/workflows/reclamation-ci.yml` compile le microservice à
chaque push et pull request. Les tests d'intégration ne sont pas exécutés par
ce workflow, car ils nécessitent une base PostgreSQL disponible.

### Intégration dans le Compose d'équipe

Après avoir récupéré la branche contenant `docker-compose.killercoda.yml` et le
dossier `killercoda`, depuis la racine du dépôt lancer :

```bash
bash killercoda/start.sh
docker compose --env-file killercoda/runtime/demo.env \
  -f docker-compose.killercoda.yml \
  -f docker-compose.reclamation.yml up -d --build
```

Le fichier `docker-compose.reclamation.yml` est un override : il ajoute une
base indépendante et le service au réseau partagé de l'équipe. Il attend les
services `rabbitmq`, `eureka-peer1`, `eureka-peer2` et `keycloak` du Compose
d'équipe.
Les noms OpenFeign par défaut (`voyages`, `MS6-PAIEMENTS` et `UTILISATEURS`)
doivent correspondre aux identifiants réellement affichés dans Eureka. Le
Gateway doit aussi autoriser publiquement `GET /reclamations/v3/api-docs` et
`GET /reclamations/v3/api-docs/**` pour que Swagger centralisé puisse charger
la spécification.

L'interface sélectionne actuellement un profil de démonstration préconfiguré
pour rattacher les réclamations ; ce mécanisme n'est pas une authentification.
L'endpoint de filtrage par utilisateur n'impose pas à lui seul une autorisation
par propriétaire. Dans l'intégration complète, le profil doit provenir du jeton
Keycloak et la Gateway/service doit appliquer les autorisations correspondantes.
