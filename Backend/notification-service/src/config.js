'use strict';
const e = process.env;
const realm = e.KEYCLOAK_ISSUER_URI || 'http://localhost:8099/realms/tabaani';
module.exports = {
  port: parseInt(e.PORT || '8085', 10),
  db: { host: e.DB_HOST || '127.0.0.1', port: +(e.DB_PORT || 5432), user: e.DB_USERNAME || 'postgres', password: e.DB_PASSWORD || '', database: e.DB_NAME || 'tabaani_notifications' },
  rabbitUrl: e.RABBIT_URL || 'amqp://guest:guest@localhost:5672',
  issuer: realm,
  jwksUri: e.KEYCLOAK_JWKS_URI || `${realm}/protocol/openid-connect/certs`,
  tokenUri: e.KEYCLOAK_TOKEN_URI || `${realm}/protocol/openid-connect/token`,
  audience: 'vehicle-rental-service',
  clientId: e.CLIENT_ID || 'tabaani-notification',
  clientSecret: e.NOTIFICATION_CLIENT_SECRET || '',
  eurekaUrls: (e.EUREKA_URL || 'http://localhost:8761/eureka/,http://localhost:8762/eureka/').split(',').map((s) => s.trim()).filter(Boolean),
  eurekaEnabled: e.EUREKA_ENABLED !== 'false',
  staticUrls: { 'VEHICLE-RENTAL-SERVICE': e.RENTAL_SERVICE_URL },
  timeoutMs: +(e.HTTP_TIMEOUT_MS || 3000),
  retryDelayMs: +(e.RETRY_DELAY_MS || 10000),
  maxRetries: +(e.MAX_RETRIES || 30),
};
