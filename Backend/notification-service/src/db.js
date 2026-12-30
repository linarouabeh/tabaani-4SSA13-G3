'use strict';
const { Pool, types } = require('pg');
const cfg = require('./config');
let pool;

types.setTypeParser(20, Number); // BIGINT et COUNT(*) en nombres

const SCHEMA = [
  `CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    "userId" VARCHAR(64) NOT NULL,
    title VARCHAR(150) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    type VARCHAR(40) NOT NULL,
    status VARCHAR(6) NOT NULL DEFAULT 'UNREAD' CHECK (status IN ('READ','UNREAD')),
    channel VARCHAR(6) NOT NULL DEFAULT 'IN_APP' CHECK (channel IN ('EMAIL','IN_APP')),
    "relatedEntityId" BIGINT,
    "relatedEntityType" VARCHAR(40),
    "createdAt" TIMESTAMPTZ NOT NULL DEFAULT now(),
    "updatedAt" TIMESTAMPTZ NOT NULL DEFAULT now()
  )`,
  'CREATE INDEX IF NOT EXISTS idx_user ON notifications ("userId", status, type)',
  // identifiants d'événements déjà traités : conservés même si la notification est supprimée
  `CREATE TABLE IF NOT EXISTS processed_events (
    "eventId" VARCHAR(150) PRIMARY KEY,
    "notificationId" BIGINT REFERENCES notifications(id) ON DELETE SET NULL,
    "processedAt" TIMESTAMPTZ NOT NULL DEFAULT now()
  )`,
];

async function init() {
  pool = new Pool({ ...cfg.db, max: 10 });
  pool.on('error', (e) => console.warn('[db]', e.message));
  for (const sql of SCHEMA) await pool.query(sql);
}

const FIELDS = ['userId', 'title', 'message', 'type', 'status', 'channel', 'relatedEntityId', 'relatedEntityType'];
const pick = (d) => FIELDS.filter((f) => d[f] !== undefined);

async function insert(conn, data) {
  const cols = pick(data);
  const r = await conn.query(
    `INSERT INTO notifications (${cols.map((c) => `"${c}"`)}) VALUES (${cols.map((_, i) => `$${i + 1}`)}) RETURNING id`,
    cols.map((c) => data[c]));
  return r.rows[0].id;
}
const findById = async (id) => (await pool.query('SELECT * FROM notifications WHERE id=$1', [id])).rows[0];

function where(filter) {
  const keys = ['userId', 'status', 'type'].filter((k) => filter[k] !== undefined);
  return { sql: keys.length ? 'WHERE ' + keys.map((k, i) => `"${k}"=$${i + 1}`).join(' AND ') : '', args: keys.map((k) => filter[k]) };
}
const count = async (w) => (await pool.query(`SELECT COUNT(*) AS total FROM notifications ${w.sql}`, w.args)).rows[0].total;

module.exports = {
  init,
  findById,
  ping: () => pool.query('SELECT 1'),
  close: () => pool.end(),
  create: async (data) => findById(await insert(pool, data)),
  async list(filter, page, size) {
    const w = where(filter);
    const n = w.args.length;
    const { rows: items } = await pool.query(
      `SELECT * FROM notifications ${w.sql} ORDER BY "createdAt" DESC, id DESC LIMIT $${n + 1} OFFSET $${n + 2}`,
      [...w.args, size, page * size]);
    const total = await count(w);
    return { items, page, size, total, totalPages: Math.ceil(total / size) };
  },
  count: (filter) => count(where(filter)),
  async update(id, data) {
    const cols = pick(data);
    await pool.query(
      `UPDATE notifications SET ${cols.map((c, i) => `"${c}"=$${i + 1}`)}, "updatedAt"=now() WHERE id=$${cols.length + 1}`,
      [...cols.map((c) => data[c]), id]);
    return findById(id);
  },
  remove: (id) => pool.query('DELETE FROM notifications WHERE id=$1', [id]),
  async alreadyProcessed(eventId) {
    return (await pool.query('SELECT 1 FROM processed_events WHERE "eventId"=$1', [eventId])).rowCount > 0;
  },
  /** Transaction : événement + notification, ou rien. false si doublon. */
  async createFromEvent(eventId, data) {
    const conn = await pool.connect();
    try {
      await conn.query('BEGIN');
      await conn.query('INSERT INTO processed_events ("eventId") VALUES ($1)', [eventId]);
      const id = await insert(conn, data);
      await conn.query('UPDATE processed_events SET "notificationId"=$1 WHERE "eventId"=$2', [id, eventId]);
      await conn.query('COMMIT');
      return true;
    } catch (err) {
      await conn.query('ROLLBACK');
      if (err.code === '23505') return false;
      throw err;
    } finally {
      conn.release();
    }
  },
};
