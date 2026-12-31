# Arrete la plateforme (les donnees sont conservees).
Set-Location $PSScriptRoot
docker compose --env-file .env.local -f docker-compose.lieux.yml -f docker-compose.location.yml -f docker-compose.local.yml -f docker-compose.integration.yml -f docker-compose.marketplace.yml -f docker-compose.covoiturage.yml down
