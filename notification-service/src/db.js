'use strict';
const mysql = require('mysql2/promise');
const cfg = require('./config');
let pool;

const SCHEMA = [
  `CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    userId BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    type VARCHAR(40) NOT NULL,
    status ENUM('READ','UNREAD') NOT NULL DEFAULT 'UNREAD',
    channel ENUM('EMAIL','IN_APP') NOT NULL DEFAULT 'IN_APP',
    relatedEntityId BIGINT NULL,
    relatedEntityType VARCHAR(40) NULL,
    createdAt DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updatedAt DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    INDEX idx_user (userId, status, type)
  ) CHARACTER SET utf8mb4`,
  // identifiants d'événements déjà traités : conservés même si la notification est supprimée
  `CREATE TABLE IF NOT EXISTS processed_events (
    eventId VARCHAR(150) PRIMARY KEY,
    notificationId BIGINT NULL,
    processedAt DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    FOREIGN KEY (notificationId) REFERENCES notifications(id) ON DELETE SET NULL
  )`,
];

async function init() {
  const { database, ...server } = cfg.db;
  const c = await mysql.createConnection(server);
  await c.query(`CREATE DATABASE IF NOT EXISTS \`${database}\``);
  await c.end();
  pool = mysql.createPool({ ...cfg.db, connectionLimit: 10, timezone: 'Z' });
  for (const sql of SCHEMA) await pool.query(sql);
}

const FIELDS = ['userId', 'title', 'message', 'type', 'status', 'channel', 'relatedEntityId', 'relatedEntityType'];
const pick = (d) => FIELDS.filter((f) => d[f] !== undefined);

async function insert(conn, data) {
  const cols = pick(data);
  const [r] = await conn.query(`INSERT INTO notifications (${cols}) VALUES (?)`, [cols.map((c) => data[c])]);
  return r.insertId;
}
const findById = async (id) => (await pool.query('SELECT * FROM notifications WHERE id=?', [id]))[0][0];

function where(filter) {
  const keys = ['userId', 'status', 'type'].filter((k) => filter[k] !== undefined);
  return { sql: keys.length ? 'WHERE ' + keys.map((k) => `${k}=?`).join(' AND ') : '', args: keys.map((k) => filter[k]) };
}

module.exports = {
  init,
  findById,
  ping: () => pool.query('SELECT 1'),
  close: () => pool.end(),
  create: async (data) => findById(await insert(pool, data)),
  async list(filter, page, size) {
    const w = where(filter);
    const [items] = await pool.query(`SELECT * FROM notifications ${w.sql} ORDER BY createdAt DESC, id DESC LIMIT ? OFFSET ?`, [...w.args, size, page * size]);
    const [[{ total }]] = await pool.query(`SELECT COUNT(*) total FROM notifications ${w.sql}`, w.args);
    return { items, page, size, total, totalPages: Math.ceil(total / size) };
  },
  async count(filter) {
    const w = where(filter);
    return (await pool.query(`SELECT COUNT(*) total FROM notifications ${w.sql}`, w.args))[0][0].total;
  },
  async update(id, data) {
    const cols = pick(data);
    await pool.query(`UPDATE notifications SET ${cols.map((c) => `${c}=?`)} WHERE id=?`, [...cols.map((c) => data[c]), id]);
    return findById(id);
  },
  remove: (id) => pool.query('DELETE FROM notifications WHERE id=?', [id]),
  async alreadyProcessed(eventId) {
    return (await pool.query('SELECT 1 FROM processed_events WHERE eventId=?', [eventId]))[0].length > 0;
  },
  /** Transaction : événement + notification, ou rien. false si doublon. */
  async createFromEvent(eventId, data) {
    const conn = await pool.getConnection();
    try {
      await conn.beginTransaction();
      await conn.query('INSERT INTO processed_events (eventId) VALUES (?)', [eventId]);
      const id = await insert(conn, data);
      await conn.query('UPDATE processed_events SET notificationId=? WHERE eventId=?', [id, eventId]);
      await conn.commit();
      return true;
    } catch (err) {
      await conn.rollback();
      if (err.code === 'ER_DUP_ENTRY') return false;
      throw err;
    } finally {
      conn.release();
    }
  },
};
