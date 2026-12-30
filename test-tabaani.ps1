# Tests de bout en bout de Tabaani, a lancer a la racine du projet apres start-all.ps1
#   powershell -ExecutionPolicy Bypass -File .\test-tabaani.ps1
#   powershell -ExecutionPolicy Bypass -File .\test-tabaani.ps1 -Pannes   (arrete puis relance des services)
# Cree des donnees de test (noms commencant par TEST).
param([switch]$Pannes)
Set-Location $PSScriptRoot
$gw = "http://localhost:8988"
$kcUrl = "http://localhost:8099"
$script:ok = 0; $script:ko = 0

function Titre($t) { Write-Host "`n=== $t ===" -ForegroundColor Cyan }
function Verif($nom, $condition, $detail = "") {
    if ($condition) { $script:ok++; Write-Host "  OK    $nom" -ForegroundColor Green }
    else { $script:ko++; Write-Host "  ECHEC $nom  $detail" -ForegroundColor Red }
}
function Api($methode, $url, $jeton, $corps) {
    $p = @{ Method = $methode; Uri = $url; UseBasicParsing = $true; TimeoutSec = 30; Headers = @{} }
    if ($jeton) { $p.Headers.Authorization = "Bearer $jeton" }
    if ($null -ne $corps) {
        $p.ContentType = "application/json; charset=utf-8"
        $p.Body = [Text.Encoding]::UTF8.GetBytes(($corps | ConvertTo-Json -Depth 6))
    }
    try {
        $r = Invoke-WebRequest @p
        $d = $null
        if ($r.Content) { try { $d = ([string]$r.Content) | ConvertFrom-Json } catch { $d = $r.Content } }
        return @{ code = [int]$r.StatusCode; data = $d }
    } catch {
        $code = 0
        if ($_.Exception.Response) { $code = [int]$_.Exception.Response.StatusCode }
        return @{ code = $code; data = $null; erreur = "$($_.Exception.Message) $($_.ErrorDetails.Message)" }
    }
}
function Attendre($secondes, [scriptblock]$test) {
    $fin = (Get-Date).AddSeconds($secondes)
    do { if (& $test) { return $true }; Start-Sleep -Seconds 2 } while ((Get-Date) -lt $fin)
    return $false
}

# ---------- Preparation ----------
if (-not (Test-Path .env.local)) { Write-Host ".env.local introuvable : lancez start-all.ps1" -ForegroundColor Red; exit 1 }
$cfg = @{}
Get-Content .env.local | ForEach-Object { $k, $v = $_ -split "=", 2; $cfg[$k] = $v }

$kc = "/opt/keycloak/bin/kcadm.sh"
docker exec tabaani-keycloak $kc config credentials --server $kcUrl --realm master --user admin --password $cfg.KC_ADMIN_PASSWORD *> $null
if ($LASTEXITCODE -ne 0) { Write-Host "Connexion admin Keycloak impossible" -ForegroundColor Red; exit 1 }
$client = "vehicle-rental-service"
$cid = (docker exec tabaani-keycloak $kc get clients -r tabaani -q clientId=$client --fields id --format csv --noquotes).Trim()
$secret = ((docker exec tabaani-keycloak $kc get "clients/$cid/client-secret" -r tabaani) -join "" | ConvertFrom-Json).value

function Jeton($user, $mdp) {
    try {
        (Invoke-RestMethod -Method Post -Uri "$kcUrl/realms/tabaani/protocol/openid-connect/token" -Body @{
            grant_type = "password"; client_id = $client; client_secret = $secret; username = $user; password = $mdp
        }).access_token
    } catch { Write-Host "Jeton refuse pour $user : $($_.ErrorDetails.Message)" -ForegroundColor Red; $null }
}
$admin = Jeton "demo-admin" $cfg.DEMO_ADMIN_PASSWORD
$user = Jeton "demo-user" $cfg.DEMO_USER_PASSWORD
if (-not $admin -or -not $user) { exit 1 }

# ---------- 1. Eureka ----------
Titre "1. Eureka"
$eu = $null
try { $eu = Invoke-RestMethod -Uri "http://localhost:8861/eureka/apps" -Headers @{ Accept = "application/json" } } catch {}
$apps = @($eu.applications.application)
foreach ($nom in "GATEWAY-SERVICE", "LIEUX-DECOUVERTE-SERVICE", "VOYAGES", "VEHICLE-RENTAL-SERVICE",
                 "PAYMENT-SERVICE", "NOTIFICATION-SERVICE", "ORCHESTRATOR-SERVICE") {
    $a = $apps | Where-Object { $_.name -eq $nom }
    Verif "$nom enregistre et UP" (@($a.instance | Where-Object { $_.status -eq "UP" }).Count -ge 1)
}

# ---------- 2. Securite Gateway ----------
Titre "2. Securite"
Verif "Sans jeton : 401" ((Api GET "$gw/location/api/vehicules").code -eq 401)
Verif "demo-user ne liste pas les cautions : 403" ((Api GET "$gw/cautions/api/paiements" $user).code -eq 403)
Verif "demo-admin liste les cautions : 200" ((Api GET "$gw/cautions/api/paiements" $admin).code -eq 200)

# ---------- 3. Lieux ----------
Titre "3. Lieux"
$n = Get-Random -Minimum 10000 -Maximum 99999
$cat = Api POST "$gw/lieux/api/categories" $admin @{ nom = "TEST-cat-$n"; description = "test" }
Verif "Creer une categorie" ($cat.code -in 200, 201) $cat.erreur
$tag = Api POST "$gw/lieux/api/tags" $admin @{ nom = "TEST-tag-$n" }
Verif "Creer un tag" ($tag.code -in 200, 201) $tag.erreur
$lieu = Api POST "$gw/lieux/api/lieux" $admin @{ nom = "TEST-lieu-$n"; adresse = "Tunis"; latitude = 36.8; longitude = 10.18; categorie = @{ id = $cat.data.id } }
Verif "Creer un lieu" ($lieu.code -eq 201) $lieu.erreur
Verif "Relire le lieu" ((Api GET "$gw/lieux/api/lieux/$($lieu.data.id)" $user).data.nom -eq "TEST-lieu-$n")
Verif "demo-user ne peut pas supprimer : 403" ((Api DELETE "$gw/lieux/api/lieux/$($lieu.data.id)" $user).code -eq 403)

# ---------- 4. Location et cautions ----------
Titre "4. Location et cautions"
function Vehicule($caution) {
    Api POST "$gw/location/api/vehicules" $admin @{ make = "TEST"; model = "M$(Get-Random -Maximum 999999)"; registrationNumber = "TEST-$(Get-Random -Maximum 99999999)"; bodyType = "SUV"; seatingCapacity = 5; city = "Tunis"; pricePerDay = 100; depositAmount = $caution }
}
function Reserver($vehiculeId, $jours, $jeton = $admin) {
    $d = (Get-Date).Date.AddDays($jours).AddHours(10)
    Api POST "$gw/location/api/locations" $jeton @{ vehicleId = $vehiculeId; pickupDateTime = $d.ToString("yyyy-MM-ddTHH:mm:ss"); returnDateTime = $d.AddDays(2).ToString("yyyy-MM-ddTHH:mm:ss") }
}
function Statut($id) { (Api GET "$gw/location/api/locations/$id" $admin).data.status }
function Caution($id) { (Api GET "$gw/cautions/api/paiements/reservation/$id" $admin).data.status }
function Inspecter($id, $type, $resultat) { Api POST "$gw/location/api/locations/$id/inspections" $admin @{ inspectionType = $type; inspectionResult = $resultat } }

$v = Vehicule 300
Verif "Creer un vehicule" ($v.code -eq 201) $v.erreur
$r = Reserver $v.data.id 30
Verif "Reserver" ($r.code -in 200, 201, 202) $r.erreur
Verif "Montant = 2 jours x 100" ([decimal]$r.data.totalAmount -eq 200)
$id = $r.data.id
Verif "Caution 300 : CONFIRMEE (RabbitMQ)" (Attendre 30 { (Statut $id) -eq "CONFIRMEE" }) "statut=$(Statut $id)"
Verif "Caution SUCCEEDED" ((Caution $id) -eq "SUCCEEDED")
Verif "Memes dates refusees : 409" ((Reserver $v.data.id 30).code -eq 409)
Verif "demo-user ne voit pas la reservation d'un autre : 403" ((Api GET "$gw/location/api/locations/$id" $user).code -eq 403)

$o = Api GET "$gw/orchestrateur/api/orchestrateur/reservations/$id/resume" $admin
Verif "Orchestrateur : reservation + caution" ($o.data.caution.status -eq "SUCCEEDED") $o.erreur

Verif "Remise des cles" ((Inspecter $id "CHECK_IN" "CONFORME").code -in 200, 201)
Verif "Statut EN_COURS" ((Statut $id) -eq "EN_COURS")
Verif "Retour conforme" ((Inspecter $id "CHECK_OUT" "CONFORME").code -in 200, 201)
Verif "Statut TERMINEE" ((Statut $id) -eq "TERMINEE")

$r2 = Reserver (Vehicule 2500).data.id 40
Verif "Caution 2500 : ANNULEE" (Attendre 30 { (Statut $r2.data.id) -eq "ANNULEE" })
Verif "Caution FAILED" ((Caution $r2.data.id) -eq "FAILED")

$r3 = Reserver (Vehicule 300).data.id 50
$null = Attendre 30 { (Statut $r3.data.id) -eq "CONFIRMEE" }
Verif "Annuler une reservation confirmee" ((Api PATCH "$gw/location/api/locations/$($r3.data.id)/annulation" $admin).code -eq 200)
Verif "Caution REFUNDED" (Attendre 30 { (Caution $r3.data.id) -eq "REFUNDED" })

$v4 = (Vehicule 300).data
$r4 = Reserver $v4.id 60
$null = Attendre 30 { (Statut $r4.data.id) -eq "CONFIRMEE" }
$null = Inspecter $r4.data.id "CHECK_IN" "CONFORME"
$null = Inspecter $r4.data.id "CHECK_OUT" "DOMMAGES_CONSTATES"
Verif "Retour avec degats : vehicule en MAINTENANCE" ((Api GET "$gw/location/api/vehicules/$($v4.id)" $admin).data.status -eq "MAINTENANCE")

# ---------- 5. Notifications ----------
Titre "5. Notifications"
$liste = Api GET "$gw/notifications/api/notifications?size=50" $admin
Verif "Des notifications existent" (@($liste.data.items).Count -gt 0) $liste.erreur
if (@($liste.data.items).Count -gt 0) {
    $nid = @($liste.data.items)[0].id
    Verif "Marquer comme lue" ((Api PATCH "$gw/notifications/api/notifications/$nid/read" $admin).code -eq 200)
}

# ---------- 6. Voyages ----------
Titre "6. Voyages"
$admin = Jeton "demo-admin" $cfg.DEMO_ADMIN_PASSWORD
$debut = (Get-Date).Date.AddDays(20).AddHours(8)
$voy = Api POST "$gw/voyages/api/trips" $admin @{ titre = "TEST-voyage-$n"; destination = "Tunis"; dateDepart = $debut.ToString("yyyy-MM-ddTHH:mm:ss"); dateRetour = $debut.AddDays(2).ToString("yyyy-MM-ddTHH:mm:ss"); nombrePlaces = 4; prix = 200; type = "ROADTRIP"; organisateurId = 1 }
Verif "Creer un voyage" ($voy.code -eq 201) $voy.erreur
$vid = $voy.data.id
Verif "Ajouter une etape liee a un lieu" ((Api POST "$gw/voyages/api/trips/$vid/etapes" $admin @{ nom = "TEST-etape"; ordre = 1; lieuId = $lieu.data.id }).code -in 200, 201)
Verif "Publier" ((Api PATCH "$gw/voyages/api/trips/$vid/publier" $admin).code -eq 200)
$part = Api POST "$gw/voyages/api/trips/$vid/participants" $admin @{ utilisateurId = 2 }
Verif "S'inscrire" ($part.code -in 200, 201) $part.erreur
Verif "Payer et confirmer" ((Api PATCH "$gw/voyages/api/trips/$vid/participants/$($part.data.id)/confirmer" $admin).code -eq 200)
Verif "Budget" ((Api GET "$gw/voyages/api/trips/$vid/budget" $admin).code -eq 200)
$lieux = Api GET "$gw/voyages/api/trips/lieux-disponibles" $admin
Verif "Integration Voyages -> Lieux (lieu reel)" (@($lieux.data | Where-Object { $_.nom -eq "TEST-lieu-$n" }).Count -eq 1)
$kit = Api GET "$gw/voyages/api/trips/$vid/kit" $admin
$modeles = @((Api GET "$gw/location/api/vehicules" $admin).data | ForEach-Object { $_.model })
Verif "Integration Voyages -> Location (vehicule reel)" ($modeles -contains $kit.data.vehicule.modele) "vehicule=$($kit.data.vehicule.modele) $($kit.erreur)"

# ---------- 7. Pannes ----------
if ($Pannes) {
    Titre "7. Pannes"
    $admin = Jeton "demo-admin" $cfg.DEMO_ADMIN_PASSWORD
    $vp = (Vehicule 300).data
    docker stop tabaani-lieux-payment-1 *> $null
    $rp = Reserver $vp.id 70
    Start-Sleep -Seconds 8
    Verif "Cautions arretees : reservation en attente" ((Statut $rp.data.id) -eq "EN_ATTENTE_CAUTION")
    docker start tabaani-lieux-payment-1 *> $null
    Verif "Cautions relancees : reservation CONFIRMEE" (Attendre 120 { (Statut $rp.data.id) -eq "CONFIRMEE" })

    docker stop tabaani-lieux-location-1 *> $null
    Start-Sleep -Seconds 5
    $k = Api GET "$gw/voyages/api/trips/$vid/kit" $admin
    Verif "Location arretee : Voyages repond avec des donnees de demonstration" ($k.code -eq 200 -and $k.data.donneesDemo)
    docker start tabaani-lieux-location-1 *> $null
    Write-Host "  Location relancee (compter 1 minute avant de la reutiliser)"
}

Write-Host "`nResultat : $script:ok reussis, $script:ko en echec" -ForegroundColor $(if ($script:ko) { "Red" } else { "Green" })
if ($script:ko) { exit 1 }
