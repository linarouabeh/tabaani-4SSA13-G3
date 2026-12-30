'use strict';
/**
 * Test d'intégration : MySQL et RabbitMQ RÉELS. Keycloak, USER et LOCATION sont remplacés
 * par une doublure HTTP locale (ce test ne valide donc pas ces trois services).
 */
const { test, before, after } = require('node:test');
const assert = require('node:assert');
const http = require('http');
const { spawn } = require('child_process');
const amqp = require('amqplib');

const STUB = 'http://127.0.0.1:19090';
const API = 'http://127.0.0.1:18085';
let stub, svc, conn, ch, jose, key, locationDown = false;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const token = (sub, roles, { exp = '5m', issuer = STUB, signer = key } = {}) =>
  new jose.SignJWT({ realm_access: { roles } }).setProtectedHeader({ alg: 'RS256', kid: 't' })
    .setSubject(sub).setIssuer(issuer).setExpirationTime(exp).sign(signer);
const call = async (method, path, tok, body) => {
  const r = await fetch(API + path, { method, headers: { ...(tok && { Authorization: `Bearer ${tok}` }), 'Content-Type': 'application/json' }, body: body && JSON.stringify(body) });
  return { status: r.status, body: r.status === 204 ? null : await r.json() };
};
const start = async () => {
  svc = spawn('node', ['src/server.js'], { stdio: 'inherit', env: { ...process.env, PORT: '18085', EUREKA_ENABLED: 'false', DB_NAME: 'notif_it', DB_USERNAME: 'it', DB_PASSWORD: 'it',
    KEYCLOAK_ISSUER_URI: STUB, KEYCLOAK_JWKS_URI: `${STUB}/certs`, KEYCLOAK_TOKEN_URI: `${STUB}/token`, USER_SERVICE_URL: STUB, RENTAL_SERVICE_URL: STUB, RETRY_DELAY_MS: '500' } });
  for (let i = 0; i < 60; i++) { try { if ((await fetch(`${API}/actuator/health`)).ok) return; } catch {} await sleep(250); }
  throw new Error('service non démarré');
};
const stop = () => new Promise((r) => { svc.once('exit', r); svc.kill('SIGTERM'); });
const emit = (rk, body) => ch.publish('tabaani.events', rk, Buffer.from(typeof body === 'string' ? body : JSON.stringify(body)), { persistent: true });
const until = async (fn) => { for (let i = 0; i < 60; i++) { if (await fn()) return; await sleep(200); } throw new Error('délai dépassé'); };
let admin, agent, alice, bob;
const total = async () => (await call('GET', '/api/notifications', admin)).body.total;

before(async () => {
  jose = await import('jose');
  const pair = await jose.generateKeyPair('RS256');
  key = pair.privateKey;
  const jwk = { ...await jose.exportJWK(pair.publicKey), kid: 't', alg: 'RS256' };
  stub = http.createServer((req, res) => {
    const send = (s, b) => { res.writeHead(s, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(b)); };
    const sub = req.headers.authorization && JSON.parse(Buffer.from(req.headers.authorization.split('.')[1], 'base64url')).sub;
    if (req.url === '/certs') return send(200, { keys: [jwk] });
    if (req.url === '/token') return send(200, { access_token: 'x.' + Buffer.from('{"sub":"svc"}').toString('base64url') + '.x', expires_in: 300 });
    if (req.url === '/api/utilisateurs/me') return send(200, { id: sub === 'alice' ? 5 : 6 });
    if (req.url.startsWith('/api/utilisateurs/')) return send(200, { fullName: 'Client Test' });
    if (locationDown) return send(503, {});
    const id = +req.url.split('/').pop();
    return id >= 900 ? send(404, {}) : send(200, { id, customerId: 5, status: 'CONFIRMEE' });
  }).listen(19090);
  conn = await amqp.connect('amqp://guest:guest@localhost:5672');
  ch = await conn.createChannel();
  for (const q of ['notification.events', 'notification.events.retry', 'notification.events.dlq']) await ch.deleteQueue(q);
  [admin, agent, alice, bob] = await Promise.all([token('adm', ['ADMIN']), token('ag', ['AGENT']), token('alice', ['CLIENT']), token('bob', ['CLIENT'])]);
  await start();
});
after(async () => { await stop(); await conn.close(); stub.close(); });

test('JWT absent, falsifié, expiré ou mauvais émetteur : 401', async () => {
  const other = (await jose.generateKeyPair('RS256')).privateKey;
  for (const t of [null, 'abc', await token('a', ['ADMIN'], { signer: other }), await token('a', ['ADMIN'], { exp: Math.floor(Date.now() / 1000) - 60 }), await token('a', ['ADMIN'], { issuer: 'http://pirate' })]) {
    assert.equal((await call('GET', '/api/notifications', t)).status, 401);
  }
});

test('CRUD, propriété, rôles, filtres et pagination', async () => {
  const body = { userId: 5, title: 'T', message: 'M', type: 'INFO' };
  assert.equal((await call('POST', '/api/notifications', alice, body)).status, 403);
  assert.equal((await call('POST', '/api/notifications', admin, { ...body, id: 9 })).status, 400);
  const { status, body: n } = await call('POST', '/api/notifications', admin, body);
  assert.equal(status, 201);
  const url = `/api/notifications/${n.id}`;
  assert.equal((await call('GET', url, alice)).status, 200);
  assert.equal((await call('GET', url, bob)).status, 403);
  assert.equal((await call('GET', url, agent)).status, 200);
  assert.equal((await call('GET', '/api/notifications?userId=5', bob)).status, 403);
  assert.equal((await call('GET', '/api/notifications', bob)).body.items.filter((x) => x.userId !== 6).length, 0);
  assert.equal((await call('DELETE', url, agent)).status, 403);
  assert.equal((await call('PATCH', `${url}/read`, bob)).status, 403);
  assert.equal((await call('GET', '/api/notifications/unread-count?userId=5', alice)).body.count >= 1, true);
  assert.equal((await call('PATCH', `${url}/read`, alice)).body.status, 'READ');
  assert.equal((await call('PUT', url, admin, { title: 'T2' })).body.title, 'T2');
  const page = (await call('GET', '/api/notifications?status=READ&type=INFO&size=1', alice)).body;
  assert.equal(page.items.length, 1);
  assert.equal((await call('DELETE', url, alice)).status, 204);
  assert.equal((await call('GET', url, admin)).status, 404);
});

test('événement : notification créée une seule fois ; invalides en DLQ', async () => {
  const base = await total();
  const id = 1 + (Date.now() % 800);
  emit('deposit.succeeded', { reservationId: id });
  emit('deposit.succeeded', { reservationId: id });
  await until(async () => (await total()) === base + 1);
  emit('deposit.succeeded', 'pas du json');
  emit('deposit.succeeded', { reservationId: 999 });
  emit('deposit.requested', { reservationId: 2, customerId: 6 });
  await until(async () => (await ch.checkQueue('notification.events.dlq')).messageCount === 3);
  assert.equal(await total(), base + 1);
});

test('LOCATION indisponible : nouvelle tentative puis traitement', async () => {
  const base = await total();
  locationDown = true;
  emit('rental.started', { reservationId: 850 });
  emit('deposit.requested', { reservationId: 851 });
  await sleep(1500);
  assert.equal(await total(), base);
  locationDown = false;
  await until(async () => (await total()) === base + 1); // 851 (850 attend le statut EN_COURS)
});

test('persistance : redémarrage et message en attente', async () => {
  const base = await total();
  await stop();
  emit('deposit.requested', { reservationId: 860 });
  await sleep(500);
  await start();
  await until(async () => (await total()) === base + 1);
});

test('OpenAPI et health publics', async () => {
  assert.equal((await fetch(`${API}/v3/api-docs`)).status, 200);
  assert.equal((await fetch(`${API}/actuator/health`)).status, 200);
});
