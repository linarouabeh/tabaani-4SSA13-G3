# PC hub en mode Wi-Fi (lancer start-all.ps1 au moins une fois avant).
#   powershell -ExecutionPolicy Bypass -File .\wlan-hub.ps1 -HubIp 192.168.1.10
param([Parameter(Mandatory)][string]$HubIp)
Set-Location $PSScriptRoot
$env:HUB_IP = $HubIp

$cfg = @{}
Get-Content .env.local | ForEach-Object { $k, $v = $_ -split "=", 2; $cfg[$k] = $v }

$compose = @("compose", "--env-file", ".env.local",
             "-f", "docker-compose.lieux.yml", "-f", "docker-compose.location.yml",
             "-f", "docker-compose.local.yml", "-f", "docker-compose.integration.yml",
             "-f", "docker-compose.wlan-hub.yml")

docker @compose down
docker @compose up -d --no-build eureka-peer1 eureka-peer2 rabbitmq keycloak gateway frontend location payment notification orchestrator
if ($LASTEXITCODE -ne 0) { exit 1 }

# Autoriser l'adresse Wi-Fi dans Keycloak
$kc = "/opt/keycloak/bin/kcadm.sh"
$ok = $false
for ($i = 0; $i -lt 40 -and -not $ok; $i++) {
    Start-Sleep -Seconds 3
    docker @compose exec -T keycloak $kc config credentials --server http://localhost:8099 --realm master --user admin --password $cfg.KC_ADMIN_PASSWORD *> $null
    $ok = ($LASTEXITCODE -eq 0)
}
if (-not $ok) { Write-Host "Keycloak ne repond pas" -ForegroundColor Red; exit 1 }
$id = docker @compose exec -T keycloak $kc get clients -r tabaani -q clientId=tabaani-frontend --fields id --format csv --noquotes
$json = '{"redirectUris":["http://localhost:4280/*","http://' + $HubIp + ':4280/*"],"webOrigins":["http://localhost:4280","http://' + $HubIp + ':4280"],"attributes":{"post.logout.redirect.uris":"+"}}'
$json | docker @compose exec -T keycloak $kc update "clients/$($id.Trim())" -r tabaani -f - -m
if ($LASTEXITCODE -ne 0) { Write-Host "Mise a jour Keycloak echouee" -ForegroundColor Red; exit 1 }

Write-Host "Application : http://${HubIp}:4280"
Write-Host "Eureka      : http://${HubIp}:8861"
