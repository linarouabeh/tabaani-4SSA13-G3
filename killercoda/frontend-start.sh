#!/bin/sh
set -eu
printf '%s\n' "$PUBLIC_URL" | grep -Eq '^https://[A-Za-z0-9.-]+$' || {
    echo "PUBLIC_URL must be a HTTPS origin without trailing slash." >&2
    exit 1
}
public_host=${PUBLIC_URL#https://}
sed "s|__PUBLIC_HOST__|$public_host|g" /opt/tabaani/nginx.conf > /etc/nginx/conf.d/default.conf
found=0
for file in /usr/share/nginx/html/main-*.js; do
    [ -f "$file" ] || continue
    if grep -Fq 'http://localhost:8099' "$file"; then
        sed -i "s|http://localhost:8099|${PUBLIC_URL}/auth|g" "$file"
    fi
    if grep -Fq "${PUBLIC_URL}/auth" "$file"; then found=1; fi
done
[ "$found" -eq 1 ] || { echo "Keycloak URL not found in Angular bundle." >&2; exit 1; }
exec /docker-entrypoint.sh nginx -g 'daemon off;'
