#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
for cmd in docker curl python3; do command -v "$cmd" >/dev/null || { echo "Missing command: $cmd"; exit 1; }; done
docker compose version >/dev/null
mirrors="$(docker info --format '{{json .RegistryConfig.Mirrors}}')"
if [[ "$mirrors" != '[]' && "$mirrors" != 'null' ]]; then
    echo "Docker registry mirrors detected. For private images, use the direct registry instead."
    echo "Do not enter confidential credentials until this is resolved."
    exit 1
fi
umask 077
mkdir -p killercoda/runtime
chmod 700 killercoda/runtime
envfile=killercoda/runtime/demo.env
if [[ ! -f "$envfile" ]]; then
    read -r -p "HTTPS public URL for Killercoda port 4280: " public_url
    public_url="${public_url%/}"
    [[ "$public_url" =~ ^https://[A-Za-z0-9.-]+$ ]] || { echo "Expected https://host (no path or port)."; exit 1; }
    printf '%s\n' "PUBLIC_URL=$public_url" > "$envfile"
    python3 - >> "$envfile" <<'PY'
import secrets
for key in ["DB_PASSWORD","RABBITMQ_PASSWORD","KC_BOOTSTRAP_ADMIN_PASSWORD","KC_DEMO_ADMIN_PASSWORD","KC_DEMO_USER_PASSWORD","KC_DEMO_CLIENT_SECRET","KC_DEMO_GATEWAY_SECRET"]:
    print(key+"="+secrets.token_hex(24))
PY
fi
chmod 600 "$envfile"
set -a
source "$envfile"
set +a

dc() { docker compose --env-file "$envfile" -f docker-compose.killercoda.yml "$@"; }
wait_http() {
    local url="$1"
    for ((i=1;i<=90;i++)); do
        if curl -fsS --max-time 4 "$url" >/dev/null 2>&1; then return 0; fi
        sleep 3
    done
    echo "Readiness timeout: $url" >&2
    dc ps >&2
    return 1
}
trap 'echo "Deployment incomplete; inspect the Compose logs before retrying." >&2' ERR

dc config --quiet
dc pull
dc up -d --no-build postgres rabbitmq keycloak eureka-peer1 eureka-peer2
echo "Waiting for RabbitMQ ..."
rabbit_ok=0
for ((i=1;i<=60;i++)); do
    if dc exec -T rabbitmq rabbitmq-diagnostics -q ping >/dev/null 2>&1; then
        rabbit_ok=1
        break
    fi
    sleep 3
done
((rabbit_ok)) || { echo "RabbitMQ not ready" >&2; exit 1; }
dc exec -T rabbitmq rabbitmqctl import_definitions /tmp/tabaani-definitions.json

wait_http "http://127.0.0.1:8099/auth/realms/tabaani/.well-known/openid-configuration"
issuer="$(curl -fsS --max-time 10 "http://127.0.0.1:8099/auth/realms/tabaani/.well-known/openid-configuration" | python3 -c 'import json,sys; print(json.load(sys.stdin)["issuer"])')"
[[ "$issuer" == "$PUBLIC_URL/auth/realms/tabaani" ]] || { echo "Unexpected OIDC issuer: $issuer"; exit 1; }

wait_http "http://127.0.0.1:8861/eureka/apps"
wait_http "http://127.0.0.1:8862/eureka/apps"
# First instance initializes the schema. The second validates it only.
dc up -d --no-build lieux-1
wait_http "http://127.0.0.1:8181/actuator/health"
dc up -d --no-build lieux-2 gateway frontend
wait_http "http://127.0.0.1:8182/actuator/health"
wait_http "http://127.0.0.1:8988/actuator/health"
wait_http "http://127.0.0.1:4280/"
wait_http "http://127.0.0.1:4280/auth/realms/tabaani/.well-known/openid-configuration"

dc ps
echo "Deployment started: $PUBLIC_URL"
echo "Next: bash killercoda/test.sh"
echo "Demo credentials are in killercoda/runtime/demo.env (private, never commit or screenshot)."
