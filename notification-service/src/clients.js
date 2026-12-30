'use strict';
/** Appels synchrones vers USER-SERVICE et VEHICLE-RENTAL-SERVICE (découverte Eureka, timeout, erreurs typées). */
const cfg = require('./config');
let eureka = null;
let serviceToken = { value: null, exp: 0 };

class UpstreamError extends Error {
  constructor(message, status) { super(message); this.status = status; }
}

function baseUrl(app) {
  if (cfg.staticUrls[app]) return cfg.staticUrls[app];
  const list = (eureka?.getInstancesByAppId(app) || []).filter((i) => i.status === 'UP');
  if (!list.length) throw new UpstreamError(`${app} introuvable dans Eureka`, 503);
  const i = list[Math.floor(Math.random() * list.length)];
  return `http://${i.ipAddr || i.hostName}:${i.port.$}`;
}

async function call(url, options = {}) {
  let res;
  try {
    res = await fetch(url, { ...options, signal: AbortSignal.timeout(cfg.timeoutMs) });
  } catch (e) {
    throw new UpstreamError(`Service indisponible (${e.name})`, 503);
  }
  if (!res.ok) throw new UpstreamError(`Réponse HTTP ${res.status}`, res.status);
  return res.json();
}

/** Jeton du compte de service (client_credentials) : indépendant de l'expiration du jeton utilisateur. */
async function getServiceToken() {
  if (Date.now() < serviceToken.exp) return serviceToken.value;
  const body = await call(cfg.tokenUri, {
    method: 'POST',
    body: new URLSearchParams({ grant_type: 'client_credentials', client_id: cfg.clientId, client_secret: cfg.clientSecret }),
  });
  serviceToken = { value: body.access_token, exp: Date.now() + (body.expires_in - 30) * 1000 };
  return serviceToken.value;
}

const get = (app, path, token) => call(baseUrl(app) + path, { headers: { Authorization: `Bearer ${token}` } });

module.exports = {
  UpstreamError,
  setEureka: (client) => { eureka = client; },
  me: (userToken) => get('USER-SERVICE', '/api/utilisateurs/me', userToken),
  user: async (id) => get('USER-SERVICE', `/api/utilisateurs/${id}`, await getServiceToken()),
  reservation: async (id) => get('VEHICLE-RENTAL-SERVICE', `/api/locations/${id}`, await getServiceToken()),
};
