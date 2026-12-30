$pw = ((Get-Content .env | Where-Object { $_ -match '^KEYCLOAK_ADMIN_PASSWORD=' }) -split '=',2)[1].Trim()
$kc = "/opt/keycloak/bin/kcadm.sh"
docker compose exec -T keycloak $kc config credentials --server http://localhost:8080 --realm master --user admin --password $pw
docker compose exec -T keycloak $kc update realms/tabaani -s registrationAllowed=true -s resetPasswordAllowed=true -s verifyEmail=true -s loginTheme=tabaani -s smtpServer.host=mailpit -s smtpServer.port=1025 -s smtpServer.from=noreply@tabaani.tn
docker compose exec -T keycloak $kc add-roles -r tabaani --rname default-roles-tabaani --rolename CLIENT
Write-Host "Termine"
