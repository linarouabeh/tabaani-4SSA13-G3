'use strict';
const amqp = require('amqplib');
const cfg = require('./config');
const db = require('./db');
const clients = require('./clients');

const EXCHANGE = 'tabaani.events';
const QUEUE = 'notification.events';
const RETRY = 'notification.events.retry';
const DLQ = 'notification.events.dlq';
const state = { up: false, received: 0, stored: 0, duplicates: 0, retried: 0, dead: 0 };

const DONE = ['CONFIRMEE', 'EN_COURS', 'TERMINEE', 'ANNULEE'];
// routingKey -> [titre, texte, statuts de réservation cohérents avec l'événement]
const EVENTS = {
  'deposit.requested': ['Réservation créée', 'a été enregistrée, caution en attente.', null],
  'reservation.confirmed': ['Réservation confirmée', 'est confirmée.', DONE],
  'deposit.succeeded': ['Caution reçue', 'est confirmée : le paiement de la caution a réussi.', DONE],
  'deposit.failed': ['Paiement refusé', 'a été annulée : la caution a été refusée.', ['ANNULEE']],
  'deposit.refunded': ['Remboursement effectué', ': votre caution a été remboursée.', ['ANNULEE']],
  'rental.started': ['Début de location', 'a commencé. Bonne route !', ['EN_COURS', 'TERMINEE']],
  'rental.completed': ['Fin de location', 'est terminée. Merci !', ['TERMINEE']],
  'reservation.cancelled': ['Réservation annulée', 'a été annulée.', ['ANNULEE']],
};

class Permanent extends Error {}

async function process_(routingKey, buffer) {
  const def = EVENTS[routingKey];
  if (!def) throw new Permanent('type d\'événement inconnu');
  let event;
  try { event = JSON.parse(buffer.toString()); } catch { throw new Permanent('JSON invalide'); }
  const id = event?.reservationId;
  if (!Number.isInteger(id) || id <= 0) throw new Permanent('reservationId manquant ou invalide');

  // Un seul événement de chaque type par réservation : identifiant stable même si le producteur republie
  const eventId = `${routingKey}:${id}`;
  if (await db.alreadyProcessed(eventId)) { state.duplicates += 1; return; }

  // On ne fait pas confiance au message : la réservation est vérifiée auprès de Location
  let reservation;
  try { reservation = await clients.reservation(id); } catch (e) {
    if (e.status === 404) throw new Permanent('réservation inexistante');
    throw e;
  }
  if (event.customerSubject != null && event.customerSubject !== reservation.customerSubject) throw new Permanent('client incohérent');
  const [title, text, statuses] = def;
  if (statuses && !statuses.includes(reservation.status)) throw new Error(`statut ${reservation.status} pas encore cohérent`);

  if (!reservation.customerSubject) throw new Permanent('réservation sans titulaire');
  const stored = await db.createFromEvent(eventId, {
    userId: reservation.customerSubject, title,
    message: `Bonjour, la réservation #${id} ${text}`,
    type: routingKey.toUpperCase().replace(/\./g, '_'),
    relatedEntityId: id, relatedEntityType: 'RESERVATION',
  });
  state[stored ? 'stored' : 'duplicates'] += 1;
}

const publish = (ch, queue, msg, routingKey, extra) => {
  const { Authorization, ...headers } = msg.properties.headers || {}; // aucun jeton dans retry / DLQ
  return new Promise((resolve, reject) => ch.publish('', queue, msg.content,
    { persistent: true, headers: { ...headers, 'x-original-routing-key': routingKey, ...extra } },
    (err) => (err ? reject(err) : resolve())));
};

async function handle(ch, msg) {
  if (!msg) return;
  state.received += 1;
  const headers = msg.properties.headers || {};
  const routingKey = headers['x-original-routing-key'] || msg.fields.routingKey;
  try {
    try {
      await process_(routingKey, msg.content);
    } catch (e) {
      const retries = (headers['x-retries'] || 0) + 1;
      const dead = e instanceof Permanent || retries > cfg.maxRetries;
      await publish(ch, dead ? DLQ : RETRY, msg, routingKey, { 'x-retries': retries, 'x-error': e.message });
      state[dead ? 'dead' : 'retried'] += 1;
      console.warn(`[rabbit] ${routingKey} ${dead ? '-> DLQ' : 'nouvelle tentative'} : ${e.message}`);
    }
    ch.ack(msg); // seulement après persistance (ou mise en sécurité dans retry / DLQ)
  } catch (e) {
    console.error(`[rabbit] message conservé : ${e.message}`);
    ch.nack(msg, false, true);
  }
}

let connection; let stopping = false;
async function connect() {
  let conn = null;
  const retry = () => { state.up = false; if (!stopping) setTimeout(connect, 5000); };
  try {
    conn = await amqp.connect(cfg.rabbitUrl);
    connection = conn;
    conn.on('error', (e) => console.warn('[rabbit]', e.message));
    conn.on('close', retry); // un seul point de reconnexion une fois connecté
    const ch = await conn.createConfirmChannel();
    ch.on('error', (e) => console.warn('[rabbit] canal :', e.message));
    ch.on('close', () => { conn.close().catch(() => {}); });
    await ch.assertExchange(EXCHANGE, 'topic', { durable: true });
    await ch.assertQueue(QUEUE, { durable: true });
    await ch.assertQueue(DLQ, { durable: true });
    await ch.assertQueue(RETRY, { durable: true, arguments: { 'x-message-ttl': cfg.retryDelayMs, 'x-dead-letter-exchange': '', 'x-dead-letter-routing-key': QUEUE } });
    for (const key of Object.keys(EVENTS)) await ch.bindQueue(QUEUE, EXCHANGE, key);
    await ch.prefetch(5);
    await ch.consume(QUEUE, (msg) => handle(ch, msg));
    state.up = true;
  } catch (e) {
    console.warn(`[rabbit] indisponible (${e.message})`);
    if (conn) conn.close().catch(() => {}); else retry();
  }
}
module.exports = { connect, state, close: async () => { stopping = true; await connection?.close(); } };
