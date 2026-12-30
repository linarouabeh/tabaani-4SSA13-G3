#!/usr/bin/env bash
# Usage : scripts/token.sh client client123   -> affiche le JWT (à coller dans Postman / Swagger "Authorize")
curl -s -X POST "${KC:-http://localhost:8180}/realms/tabaani/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=tabaani-frontend -d username="${1:-client}" -d password="${2:-client123}" | jq -r .access_token
