import { KeycloakConfig, KeycloakInitOptions } from 'keycloak-js';

export const keycloakConfig: KeycloakConfig = {
  url: `http://${window.location.hostname}:8099`,
  realm: 'tabaani',
  clientId: 'tabaani-frontend',
};

export const keycloakInitOptions: KeycloakInitOptions = {
  onLoad: 'check-sso',
  pkceMethod: 'S256',
  checkLoginIframe: false,
};

export const LIEUX_CLIENT_ID = 'lieux-decouverte-service';
