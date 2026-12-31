# Lance toute la plateforme Tabaani avec Docker Desktop.
#   powershell -ExecutionPolicy Bypass -File .\start-all.ps1
#   -Reset : efface les bases et le realm de ce projet avant de demarrer
param([switch]$Reset)

Set-Location $PSScriptRoot

function Check($etape) {
    if ($LASTEXITCODE -ne 0) { Write-Host "ECHEC : $etape" -ForegroundColor Red; exit 1 }
}
function Step($texte) { Write-Host "`n=== $texte ===" -ForegroundColor Cyan }
function NewSecret { "T" + [guid]::NewGuid().ToString("N").Substring(0, 20) }

docker info *> $null
Check "Docker Desktop n'est pas demarre"

Step "Mots de passe (.env.local)"
if (-not (Test-Path .env.local)) {
    $lignes = foreach ($nom in "DB_PASSWORD", "RABBITMQ_PASSWORD", "NOTIFICATION_CLIENT_SECRET",
                               "KC_ADMIN_PASSWORD", "DEMO_ADMIN_PASSWORD", "DEMO_USER_PASSWORD") {
        "$nom=$(NewSecret)"
    }
    $lignes += "A1_RABBITMQ_PASSWORD=" + ($lignes[1] -split "=")[1]
    Set-Content -Path .env.local -Value $lignes -Encoding ascii
}
$cfg = @{}
Get-Content .env.local | ForEach-Object { $k, $v = $_ -split "=", 2; $cfg[$k] = $v }

Step "Realm Keycloak"
$realm = Get-Content -Raw -Encoding UTF8 killercoda\realm\tabaani-realm.json
$realm = $realm.Replace('${PUBLIC_URL}', 'http://localhost:4280')
$realm = $realm.Replace('${KC_DEMO_ADMIN_PASSWORD}', $cfg.DEMO_ADMIN_PASSWORD)
$realm = $realm.Replace('${KC_DEMO_USER_PASSWORD}', $cfg.DEMO_USER_PASSWORD)
$realm = $realm.Replace('${KC_DEMO_CLIENT_SECRET}', (NewSecret))
$realm = $realm.Replace('${KC_DEMO_GATEWAY_SECRET}', (NewSecret))
$realm = $realm.Replace('"clientId": "tabaani-notification",',
    '"clientId": "tabaani-notification", "secret": "' + $cfg.NOTIFICATION_CLIENT_SECRET + '",')
New-Item -ItemType Directory -Force .local\realm | Out-Null
[IO.File]::WriteAllText("$PSScriptRoot\.local\realm\tabaani-realm.json", $realm)

$compose = @("compose", "--env-file", ".env.local",
             "-f", "docker-compose.lieux.yml",
             "-f", "docker-compose.location.yml",
             "-f", "docker-compose.local.yml",
             "-f", "docker-compose.integration.yml",
             "-f", "docker-compose.marketplace.yml",
             "-f", "docker-compose.covoiturage.yml")

docker network inspect tabaani-network *> $null
if ($LASTEXITCODE -ne 0) { docker network create tabaani-network | Out-Null; Check "creation du reseau" }

if ($Reset) {
    Step "Suppression des anciennes donnees"
    docker @compose down -v
    Check "reset"
}

Step "Construction des images (long la premiere fois)"
Push-Location "$PSScriptRoot\Backend\covoiturage-service"
try {
    .\mvnw.cmd package -DskipTests
    Check "packaging Maven Covoiturage"
} finally {
    Pop-Location
}
$images = [ordered]@{
    "tabaani/eureka:1.0.0"             = "Backend\eureka-server"
    "tabaani/api-gateway:1.2.1"           = "Backend\gateway-service\gateway-service"
    "tabaani/ms-lieux:1.1.3"  = "Backend\lieux-decouverte-service"
    "tabaani/frontend-angular:1.1.0"                  = "Frontend\tabaani-front"
}
foreach ($image in $images.Keys) {
    docker build -t $image $images[$image]
    Check "construction de $image"
}
foreach ($service in "location", "payment", "notification", "orchestrator", "voyages", "marketplace-mock", "marketplace-1", "covoiturage-1") {
    docker @compose build $service
    Check "construction de $service"
}

Step "RabbitMQ"
docker @compose up -d rabbitmq
Check "demarrage de RabbitMQ"
$pret = $false
for ($i = 0; $i -lt 40 -and -not $pret; $i++) {
    Start-Sleep -Seconds 3
    docker @compose exec -T rabbitmq rabbitmqctl await_startup *> $null
    $pret = ($LASTEXITCODE -eq 0)
}
if (-not $pret) { Write-Host "RabbitMQ ne repond pas" -ForegroundColor Red; exit 1 }
docker @compose exec -T rabbitmq rabbitmqctl import_definitions /tmp/tabaani-definitions.json
Check "import des files RabbitMQ"

Step "Demarrage de tous les services"
docker @compose up -d --no-build
Check "demarrage"
docker @compose ps

Write-Host @"

Attendre 1 a 2 minutes, puis :
  Application : http://localhost:4280
  Keycloak    : http://localhost:8099   (admin / $($cfg.KC_ADMIN_PASSWORD))
  Eureka      : http://localhost:8861
  RabbitMQ    : http://localhost:$(if ($env:TABAANI_RABBIT_UI_PORT) { $env:TABAANI_RABBIT_UI_PORT } else { 15672 })

Comptes de l'application :
  demo-admin / $($cfg.DEMO_ADMIN_PASSWORD)
  demo-user  / $($cfg.DEMO_USER_PASSWORD)
"@ -ForegroundColor Green
