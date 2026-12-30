'use strict';
const express = require('express');
const swaggerUi = require('swagger-ui-express');
const authenticate = require('./auth');
const db = require('./db');
const clients = require('./clients');
const messaging = require('./messaging');
const openapi = require('./openapi');

class HttpError extends Error {
  constructor(status, detail) { super(detail); this.status = status; }
}
const wrap = (fn) => (req, res, next) => fn(req, res).catch(next);
const isAdmin = (req) => req.auth.roles.includes('ADMIN');
const isStaff = (req) => isAdmin(req) || req.auth.roles.includes('AGENT'); // AGENT = « EMPLOYEE »
const positive = (v) => (/^[1-9]\d{0,15}$/.test(String(v)) ? Number(v) : null);

const ownId = (req) => req.auth.sub;

const LIMITS = { title: 150, message: 1000, type: 40, relatedEntityType: 40 };
/** DTO d'entrée : liste blanche + validation. */
function dto(body, required) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) throw new HttpError(400, 'Corps JSON attendu');
  const out = {};
  for (const [k, v] of Object.entries(body)) {
    let ok = false;
    if (k in LIMITS) ok = typeof v === 'string' && v.trim().length > 0 && v.length <= LIMITS[k];
    else if (k === 'userId') ok = typeof v === 'string' && v.length > 0 && v.length <= 64;
    else if (k === 'relatedEntityId') ok = Number.isSafeInteger(v) && v > 0;
    else if (k === 'status') ok = ['READ', 'UNREAD'].includes(v);
    else if (k === 'channel') ok = ['EMAIL', 'IN_APP'].includes(v);
    if (!ok) throw new HttpError(400, `Champ invalide : ${k}`);
    out[k] = v;
  }
  const missing = required.filter((k) => out[k] === undefined);
  if (missing.length) throw new HttpError(400, `Champs obligatoires : ${missing.join(', ')}`);
  if (!Object.keys(out).length) throw new HttpError(400, 'Aucun champ à modifier');
  return out;
}

/** Filtre limité aux notifications que l'appelant a le droit de voir. */
async function scope(req) {
  const filter = {};
  const { userId, status, type } = req.query;
  if (userId !== undefined) {
    if (typeof userId !== 'string' || !userId || userId.length > 64) throw new HttpError(400, 'userId invalide');
    filter.userId = userId;
  }
  if (!isStaff(req)) {
    const mine = ownId(req);
    if (filter.userId && filter.userId !== mine) throw new HttpError(403, 'Accès refusé');
    filter.userId = mine;
  }
  if (typeof status === 'string') filter.status = status;
  if (typeof type === 'string') filter.type = type;
  return filter;
}

/** Charge la notification et applique la règle propriétaire / staff. */
async function load(req, { write = false } = {}) {
  const n = positive(req.params.id) && await db.findById(req.params.id);
  const allowed = n && (isAdmin(req) || (!write && isStaff(req)) || n.userId === ownId(req));
  if (!n) throw new HttpError(404, 'Notification introuvable');
  if (!allowed) throw new HttpError(403, 'Accès refusé');
  return n;
}
const adminOnly = (req) => { if (!isAdmin(req)) throw new HttpError(403, 'Réservé à ADMIN'); };

const app = express();
app.use(express.json({ limit: '32kb' }));

app.get('/actuator/health', wrap(async (_req, res) => {
  const database = await db.ping().then(() => 'UP', () => 'DOWN');
  const rabbit = messaging.state.up ? 'UP' : 'DOWN';
  const up = database === 'UP' && rabbit === 'UP';
  res.status(up ? 200 : 503).json({ status: up ? 'UP' : 'DOWN', components: { db: { status: database }, rabbit: { status: rabbit } } });
}));
app.get('/actuator/info', (_req, res) => res.json({ app: { name: 'Notification Service', version: '2.0.0' } }));
app.get('/v3/api-docs', (_req, res) => res.json(openapi));
app.use('/swagger-ui', swaggerUi.serve, swaggerUi.setup(openapi));

app.get('/actuator/metrics', authenticate, (req, res) => {
  adminOnly(req);
  res.json({ uptime: process.uptime(), memory: process.memoryUsage().rss, messaging: messaging.state });
});

const api = express.Router();
api.use(authenticate);
api.get('/', wrap(async (req, res) => {
  const page = Math.max(0, parseInt(req.query.page, 10) || 0);
  const size = Math.min(100, Math.max(1, parseInt(req.query.size, 10) || 20));
  res.json(await db.list(await scope(req), page, size));
}));
api.get('/unread-count', wrap(async (req, res) => res.json({ count: await db.count({ ...await scope(req), status: 'UNREAD' }) })));
api.get('/:id', wrap(async (req, res) => res.json(await load(req))));
api.post('/', wrap(async (req, res) => {
  adminOnly(req);
  const data = dto(req.body, ['userId', 'title', 'message', 'type']);
  res.status(201).json(await db.create(data));
}));
api.put('/:id', wrap(async (req, res) => {
  adminOnly(req);
  await load(req, { write: true });
  res.json(await db.update(req.params.id, dto(req.body, [])));
}));
api.patch('/:id/read', wrap(async (req, res) => {
  await load(req, { write: true });
  res.json(await db.update(req.params.id, { status: 'READ' }));
}));
api.delete('/:id', wrap(async (req, res) => {
  await load(req, { write: true });
  await db.remove(req.params.id);
  res.status(204).end();
}));
app.use('/api/notifications', api);

app.use((err, _req, res, _next) => {
  let status = err.status || 500;
  if (err instanceof clients.UpstreamError) status = [401, 403].includes(err.status) ? 403 : 503;
  if (status >= 500) console.error('[http]', err.message);
  res.status(status).json({ status, detail: status === 500 ? 'Erreur interne' : err.message });
});
module.exports = app;
