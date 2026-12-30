# Guide : fusion, tests locaux, puis tests en Wi-Fi

## 0. Ce qui a été fusionné
| Sujet | Choix |
|---|---|
| Location, cautions, notifications, orchestrateur | repris de l'archive 1 |
| Voyages (backend, pages, images, documentation, README) | repris de l'archive 2 |
| Lieux | identique dans les deux |
| Gateway | routes de l'archive 1 (complètes), Swagger public étendu à `/voyages` |
| Eureka | archive 1 (peer1/peer2) ; l'archive 2 avait une IP en dur et une dépendance RabbitMQ inutile |
| Routes, menu, package.json Angular | union des deux |
| `docker-compose.yml` de l'archive 2 | renommé `docker-compose.voyages-standalone.yml` |
| Écartés | `node_modules` racine, `package.json` racine, logs, `.vscode`, `.env.local`, `.local/` |

Corrections :
- Voyages appelait `location-voitures` (inexistant) et attendait `modele`, `type`... Il appelle maintenant
  `VEHICLE-RENTAL-SERVICE` et lit `model`, `bodyType`, `seatingCapacity`, `pricePerDay`, `status` (à signaler à Lina).
- IP personnelles retirées de la configuration de Voyages.
- L'adresse Keycloak du frontend suit maintenant l'hôte de la page.

**Vérifié :** le frontend compile (sans l'intégration des polices Google, pas d'accès Internet).
**Non vérifié :** compilation Java, images Docker, exécution. C'est l'objet des étapes 2 à 4.

## 1. Git (PowerShell)
Dézippez la fusion dans `C:\tabaani-fusion`, puis :

    git clone <URL_DU_DEPOT> tabaani
    cd tabaani
    git switch -c integration/fusion
    robocopy C:\tabaani-fusion\tabaani-4SSA13-G3-integration-v2.0 . /E
    git rm -r --ignore-unmatch Backend/eureka-server/src/main/java/tn/esprit/tabaani/eureka_server Backend/eureka-server/src/test/java/tn/esprit/tabaani/eureka_server
    git rm -r --cached --ignore-unmatch node_modules package.json package-lock.json
    git add -A
    git status

Contrôlez que `.env.local`, `.local/`, `node_modules/`, `target/` n'apparaissent pas. Ensuite :

    git commit -m "Integration Voyages + Location, correction de l'appel Voyages vers Location"
    git push -u origin integration/fusion

Ne fusionnez dans `main` (Pull Request) qu'après les étapes 2 et 3. `main` reste intacte en attendant.

## 2. Test en local (tout sur votre PC)
Prérequis : Docker Desktop (Compose 2.24 ou plus : `docker compose version`), environ 8 Go de RAM libres.

Si vous aviez déjà lancé le projet, copiez votre ancien `.env.local` à la racine (les bases gardent ses mots de passe).

    powershell -ExecutionPolicy Bypass -File .\start-all.ps1

Puis :

    docker ps
    docker logs -f <nom_du_conteneur>     # en cas d'erreur

- Eureka http://localhost:8861 : GATEWAY-SERVICE, LIEUX-DECOUVERTE-SERVICE, VOYAGES, VEHICLE-RENTAL-SERVICE,
  PAYMENT-SERVICE, NOTIFICATION-SERVICE, ORCHESTRATOR-SERVICE.
- Application http://localhost:4280. Les mots de passe `demo-admin` / `demo-user` s'affichent à la fin du script.

## 3. Test par le front
| # | Service | Action | Résultat attendu |
|---|---|---|---|
| 1 | Keycloak | Se connecter avec demo-admin | Nom affiché, menu actif |
| 2 | Lieux | `/lieux` : ajouter une catégorie puis un lieu | Le lieu apparaît et reste après F5 |
| 3 | Lieux | Ouvrir le lieu, « optimisation transport » | Véhicules de la location proposés |
| 4 | Location | `/location` : ajouter un véhicule | Nouvelle carte |
| 5 | Location + cautions | Réserver avec caution 300 | `/location/reservations` : confirmée après quelques secondes |
| 6 | Cautions | Véhicule avec caution 2500, réserver | Réservation annulée |
| 7 | Location | Confirmée : remettre les clés puis retour conforme | Statut mis à jour |
| 8 | Notifications | `/notifications` | Messages liés aux réservations |
| 9 | Voyages | `/voyages/nouveau` puis `/mes-voyages` | Voyage créé |
| 10 | Voyages | Fiche voyage : inscription, budget, kit | Le kit cite VOS véhicules (Clio 5, 208, Duster...), sans mention « démo » |

Le test 10 prouve l'intégration Voyages vers Location.

Absents des deux archives : Covoiturage, Réclamations, Paiements (MS6) et Marketplace. Leurs pages ou appels
renverront une erreur (503) ou des données de démonstration tant que ces services ne sont pas ajoutés.

## 4. Mode Wi-Fi : un microservice par PC
Votre PC est le **hub** : Gateway, Eureka, Keycloak, RabbitMQ, frontend, et vos services (location, cautions,
notifications, orchestrateur). Chaque camarade ne lance que son service et sa base.

1. Tous sur le même réseau. Le Wi-Fi d'une école bloque souvent les PC entre eux : préférez un partage de connexion.
2. Chacun relève son IPv4 avec `ipconfig`.
3. Sur chaque PC, PowerShell **administrateur** :

       New-NetFirewallRule -DisplayName "Tabaani" -Direction Inbound -Protocol TCP -Action Allow -LocalPort 4280,5672,8080-8086,8099,8861,8862,8988 -Profile Any

   Supprimez la règle après la démo : `Remove-NetFirewallRule -DisplayName "Tabaani"`.
4. Hub (exemple d'IP 192.168.43.10), après l'étape 2 :

       powershell -ExecutionPolicy Bypass -File .\wlan-hub.ps1 -HubIp 192.168.43.10

5. Camarade : récupère la même branche Git et crée `.env.wlan` à la racine :

       HUB_IP=192.168.43.10
       SERVICE_IP=<son IP>
       DB_PASSWORD=<au choix>
       RABBITMQ_PASSWORD=<celui de VOTRE .env.local>

       docker compose --env-file .env.wlan -f docker-compose.wlan-member.yml --profile voyages up -d --build

   (`--profile lieux` pour Lieux.)
6. Tous les navigateurs (le vôtre aussi) : ouvrez `chrome://flags/#unsafely-treat-insecure-origin-as-secure`,
   ajoutez `http://192.168.43.10:4280`, activez, relancez Chrome. Sans cela la connexion Keycloak échoue en HTTP.
7. Ouvrez `http://192.168.43.10:4280` et refaites le tableau de l'étape 3.

Contrôles : sur http://192.168.43.10:8861, chaque service doit montrer l'IP du bon PC. Depuis le hub :
`Test-NetConnection <IP_camarade> -Port 8081`. Si une IP change, relancez l'étape 4 (et les camarades corrigent `.env.wlan`).

Retour en local : `.\stop-all.ps1` puis `.\start-all.ps1`.
