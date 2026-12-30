# Intégrer un nouveau microservice
1. Copier le dossier à la racine, avec son `Dockerfile`.
2. Eureka : `spring.application.name` en MAJUSCULES, port libre, `defaultZone: ${EUREKA_URL:http://localhost:8761/eureka/,http://localhost:8762/eureka/}`.
3. Actuator : exposer `health,info,metrics`.
4. Gateway (`api-gateway/.../application.yml`) : route `lb://NOM` + `Path=/api/xxx/**`, et la route `/xxx/v3/api-docs` pour Swagger.
5. Base : ajouter `CREATE DATABASE xxx_db;` dans `database/init-all.sql` (rejoué seulement sur un volume MySQL neuf).
6. `docker-compose.yml` : copier le bloc `user-service`, changer nom, image, base et port.
7. Sécurité : la Gateway exige un jeton ; ajouter les règles de rôles dans le MS.
8. RabbitMQ : exchange `tabaani.events`, convenir des routing keys et du JSON avant de coder.

## Lancer
`docker compose up --build -d` puis front http://localhost:3000, Gateway http://localhost:8090.
