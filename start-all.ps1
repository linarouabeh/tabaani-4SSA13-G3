# Demarrage Tabaani avec Docker. A placer a cote de docker-compose.yml.
Set-Location $PSScriptRoot

if (-not (Test-Path "docker-compose.yml")) {
    Write-Host "ERREUR : place start.ps1 dans le dossier qui contient docker-compose.yml" -ForegroundColor Red
    exit 1
}
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "ERREUR : demarre Docker Desktop puis relance le script" -ForegroundColor Red
    exit 1
}

# Creation du .env (valeurs de developpement local) ou ajout des variables manquantes
$valeurs = [ordered]@{
    GATEWAY_PORT               = "8090"
    DOCKERHUB_USER             = "tabaani"
    MYSQL_ROOT_PASSWORD        = "root"
    KEYCLOAK_ADMIN_PASSWORD    = "admin"
    NOTIFICATION_CLIENT_SECRET = "tabaani-notif-" + [guid]::NewGuid().ToString("N")
}
$lignes = @()
if (Test-Path ".env") { $lignes = @(Get-Content ".env") }
foreach ($nom in $valeurs.Keys) {
    if (-not ($lignes -match "^$nom=")) { $lignes += "$nom=$($valeurs[$nom])" }
}
Set-Content -Path ".env" -Value $lignes -Encoding ascii

docker compose config -q
if ($LASTEXITCODE -ne 0) { Write-Host "ERREUR dans la configuration" -ForegroundColor Red; exit 1 }

Write-Host "Construction et demarrage (long la premiere fois)..." -ForegroundColor Cyan
docker compose up -d --build --remove-orphans
if ($LASTEXITCODE -ne 0) {
    Write-Host "ECHEC : copie les dernieres lignes d'erreur ci-dessus" -ForegroundColor Red
    exit 1
}

docker compose ps
Write-Host ""
Write-Host "Attends 1 a 2 minutes, puis ouvre :" -ForegroundColor Green
Write-Host "  Frontend : http://localhost:3000"
Write-Host "  Swagger  : http://localhost:8090/swagger-ui.html"
Write-Host "  Eureka   : http://localhost:8761"
Write-Host "  Keycloak : http://localhost:8180"
Write-Host "  RabbitMQ : http://localhost:15672"