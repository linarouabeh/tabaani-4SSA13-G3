# TABAANI — Covoiturage avec Docker Desktop

## Fichiers et fonctionnement

- `src/main/resources/application-docker.properties` configure PostgreSQL, RabbitMQ et le journal. Eureka est désactivé uniquement pour le test Docker individuel. IntelliJ conserve `application.properties` et sa variable `DB_PASSWORD` sans activer ce profil.
- `docker-compose.yml` relie les trois conteneurs à `tabaani-network`. Compose attend les contrôles de santé de PostgreSQL et RabbitMQ avant de lancer Spring Boot.
- `.env.example` donne les noms des variables. Le fichier local `.env` contient les identifiants et reste exclu de Git via `.gitignore`. Sur une nouvelle machine, copier le modèle si le fichier manque et remplir les deux mots de passe distincts avant le premier démarrage. Les variables PowerShell existantes ont priorité sur le fichier.
- Le Dockerfile existant copie le JAR Maven dans une image Java 17. Le contexte défini par `.dockerignore` exclut `.env`. Les secrets sont fournis au démarrage. Éviter de partager la sortie de `docker compose config` sans `--quiet`.

| Service | Rôle | Volume Compose |
| --- | --- | --- |
| postgres-covoiturage | PostgreSQL 16 héberge tabaani_covoiturage sur le port interne 5432 | postgres-data |
| rabbitmq | RabbitMQ 4 transporte les événements A1 sur le port interne 5672 et fournit Management | rabbitmq-data |
| covoiturage | API Spring Boot sur 8082 avec profil docker et journal /app/logs/covoiturage.log | logs |

Les volumes nommés persistent entre les arrêts. Modifier le fichier local seul ne change pas les comptes déjà initialisés dans les volumes.

## Démarrer depuis PowerShell

Depuis la racine du microservice, avec Docker Desktop en mode Linux, reconstruire après chaque changement de code ou de ressources.

```powershell
$env:JAVA_HOME = "$HOME\.jdks\corretto-17.0.18"
.\mvnw.cmd clean package -DskipTests
docker build -t tabaani-covoiturage:1.0 .
docker compose config --quiet
docker compose up -d
docker compose ps
```

Pour relancer avec la même image, seules les trois dernières commandes sont nécessaires. Attendre le démarrage de Spring avant de consulter Actuator.

## Vérifications et arrêt

```powershell
docker compose logs --tail 100 covoiturage
docker compose exec postgres-covoiturage pg_isready -d tabaani_covoiturage -U tabaani
docker compose exec rabbitmq rabbitmqctl list_queues name durable messages
docker compose exec covoiturage ls -l /app/logs
docker network inspect tabaani-network
docker volume ls --filter label=com.docker.compose.project=tabaani-covoiturage
docker compose stop
```

Remplacer `tabaani` dans la commande PostgreSQL si POSTGRES_USER change. La dernière commande arrête les conteneurs et conserve les données.

- [Actuator](http://localhost:8083/actuator/health) doit indiquer `UP`.
- [Swagger UI](http://localhost:8083/swagger-ui/index.html) et [OpenAPI](http://localhost:8083/v3/api-docs) permettent de consulter les routes.
- [RabbitMQ Management](http://localhost:15673/) utilise RABBITMQ_USERNAME et RABBITMQ_PASSWORD du fichier local. Dans Queues and Streams, vérifier `trajet.evenements.v1`. Spring déclare les files lors de la première connexion AMQP. Consulter Actuator pour ouvrir cette connexion si nécessaire.

## Exigences et suite du projet

Le déploiement individuel couvre les trois services, le réseau commun, les trois volumes, les contrôles de santé, le profil dédié et les identifiants externes. Seuls les ports locaux 8083 et 15673 sont publiés sur la boucle locale Windows.

1. Pour Docker Hub, choisir le dépôt du groupe, vérifier le contenu de l’image, puis après accord se connecter, étiqueter la version et la publier. Référencer cette version dans le Compose global.
2. Dans le Compose global, partager le réseau et le broker, réactiver Eureka avec `EUREKA_CLIENT_ENABLED=true`, remplacer les adresses du registre et les paramètres d’instance locaux par ceux du réseau Docker. Prévoir une configuration de santé adaptée au groupe.
3. Vérifier la résolution des services Feign `lieux-decouverte-service` (F1) et `ms6-paiements` (F2), puis tester les appels et la consommation des événements A1 avec les partenaires. Ces tests nécessitent les autres services.
