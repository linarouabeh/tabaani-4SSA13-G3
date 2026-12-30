#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
envfile=killercoda/runtime/demo.env
[[ -f "$envfile" ]] || { echo "Run start.sh first."; exit 1; }
set -a
source "$envfile"
set +a
dc() { docker compose --env-file "$envfile" -f docker-compose.killercoda.yml "$@"; }
token_url=http://127.0.0.1:8099/auth/realms/tabaani/protocol/openid-connect/token
get_token() {
    curl -fsS --max-time 15 "$token_url" \
      --data-urlencode grant_type=password \
      --data-urlencode client_id=lieux-decouverte-service \
      --data-urlencode "client_secret=$KC_DEMO_CLIENT_SECRET" \
      --data-urlencode "username=$1" \
      --data-urlencode "password=$2" |
      python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])'
}
admin_token="$(get_token demo-admin "$KC_DEMO_ADMIN_PASSWORD")"
user_token="$(get_token demo-user "$KC_DEMO_USER_PASSWORD")"
trap 'unset admin_token user_token' EXIT

# Avoid deleting real records. The demo DB is separate from the local DB.
exists="$(dc exec -T postgres psql -U postgres -d tabaani_lieux -tA -c 'SELECT COUNT(*) FROM lieu WHERE id=999999;')"
[[ "$exists" == "0" ]] || { echo "Safety check failed: refusing DELETE."; exit 1; }

pass=0
total=0
check() {
    local label="$1" expected="$2" actual
    shift 2
    actual="$(curl -sS --max-time 15 -o /dev/null -w '%{http_code}' "$@" || true)"
    total=$((total+1))
    if [[ "$actual" == "$expected" ]]; then
        pass=$((pass+1)); printf 'OK   %-30s HTTP %s\n' "$label" "$actual"
    else
        printf 'FAIL %-30s HTTP %s (expected %s)\n' "$label" "${actual:-none}" "$expected"
    fi
}

for port in 8181 8182 8988; do
    check "Health $port" 200 "http://127.0.0.1:$port/actuator/health"
done

# Eureka may take a little time to propagate the two new registrations.
for ((i=1;i<=30;i++)); do
    status="$(curl -sS --max-time 5 -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $admin_token" http://127.0.0.1:8988/lieux/api/lieux || true)"
    [[ "$status" == 200 ]] && break
    sleep 2
done

for url in \
    http://127.0.0.1:8181/api/lieux \
    http://127.0.0.1:8182/api/lieux \
    http://127.0.0.1:8988/lieux/api/lieux \
    http://127.0.0.1:4280/api/lieux; do
    echo "=== $url ==="
    check "No JWT" 401 "$url"
    check "Invalid JWT" 401 -H 'Authorization: Bearer invalid-token' "$url"
    check "ADMIN GET" 200 -H "Authorization: Bearer $admin_token" "$url"
    check "USER GET" 200 -H "Authorization: Bearer $user_token" "$url"
    check "USER DELETE" 403 -X DELETE -H "Authorization: Bearer $user_token" "$url/999999"
    check "ADMIN DELETE missing ID" 404 -X DELETE -H "Authorization: Bearer $admin_token" "$url/999999"
done
printf '\nRESULT: %s/%s tests passed\n' "$pass" "$total"
dc exec -T rabbitmq rabbitmqctl list_queues name durable consumers
dc exec -T rabbitmq rabbitmqctl list_policies
for port in 8861 8862; do
    curl -fsS --max-time 10 -H 'Accept: application/json' "http://127.0.0.1:$port/eureka/apps/LIEUX-DECOUVERTE-SERVICE" |
      python3 -c 'import json,sys; d=json.load(sys.stdin); xs=d["application"]["instance"]; print("\nEureka "+sys.argv[1]+":"); [print(x["instanceId"],x["status"]) for x in xs]' "$port"
done
[[ "$pass" == "$total" ]]
