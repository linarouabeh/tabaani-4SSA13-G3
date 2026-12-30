'use strict';
const id = { name: 'id', in: 'path', required: true, schema: { type: 'integer' } };
const q = (name, schema) => ({ name, in: 'query', schema });
const json = (ref) => ({ content: { 'application/json': { schema: { $ref: `#/components/schemas/${ref}` } } } });
const errors = { 400: { description: 'Données invalides', ...json('Error') }, 401: { description: 'JWT absent, invalide ou expiré', ...json('Error') },
  403: { description: 'Accès refusé', ...json('Error') }, 404: { description: 'Introuvable', ...json('Error') }, 503: { description: 'Dépendance indisponible', ...json('Error') } };
const op = (summary, ok, extra = {}) => ({ summary, responses: { ...ok, ...errors }, ...extra });
const one = { 200: { description: 'OK', ...json('Notification') } };
const filters = [q('userId', { type: 'integer' }), q('status', { type: 'string', enum: ['READ', 'UNREAD'] }), q('type', { type: 'string' })];
const properties = {
  userId: { type: 'integer' }, title: { type: 'string', maxLength: 150 }, message: { type: 'string', maxLength: 1000 }, type: { type: 'string', maxLength: 40 },
  status: { type: 'string', enum: ['READ', 'UNREAD'] }, channel: { type: 'string', enum: ['EMAIL', 'IN_APP'] },
  relatedEntityId: { type: 'integer' }, relatedEntityType: { type: 'string', maxLength: 40 },
};
module.exports = {
  openapi: '3.0.3',
  info: { title: 'Tabaani - Notification Service', version: '2.0.0' },
  security: [{ bearer: [] }],
  paths: {
    '/api/notifications': {
      get: op('Liste paginée (CLIENT : les siennes)', { 200: { description: 'OK', ...json('Page') } }, { parameters: [...filters, q('page', { type: 'integer', default: 0 }), q('size', { type: 'integer', default: 20, maximum: 100 })] }),
      post: op('Créer (ADMIN)', { 201: { description: 'Créée', ...json('Notification') } }, { requestBody: { required: true, ...json('NotificationCreate') } }),
    },
    '/api/notifications/unread-count': { get: op('Nombre de non lues', { 200: { description: 'OK', ...json('Count') } }, { parameters: [filters[0]] }) },
    '/api/notifications/{id}': {
      parameters: [id],
      get: op('Consulter', one),
      put: op('Modifier (ADMIN)', one, { requestBody: { required: true, ...json('NotificationUpdate') } }),
      delete: op('Supprimer (propriétaire ou ADMIN)', { 204: { description: 'Supprimée' } }),
    },
    '/api/notifications/{id}/read': { parameters: [id], patch: op('Marquer comme lue', one) },
  },
  components: {
    securitySchemes: { bearer: { type: 'http', scheme: 'bearer', bearerFormat: 'JWT' } },
    schemas: {
      NotificationCreate: { type: 'object', required: ['userId', 'title', 'message', 'type'], properties },
      NotificationUpdate: { type: 'object', properties },
      Notification: { type: 'object', properties: { id: { type: 'integer' }, ...properties, createdAt: { type: 'string', format: 'date-time' }, updatedAt: { type: 'string', format: 'date-time' } } },
      Page: { type: 'object', properties: { items: { type: 'array', items: { $ref: '#/components/schemas/Notification' } }, page: { type: 'integer' }, size: { type: 'integer' }, total: { type: 'integer' }, totalPages: { type: 'integer' } } },
      Count: { type: 'object', properties: { count: { type: 'integer' } } },
      Error: { type: 'object', properties: { status: { type: 'integer' }, detail: { type: 'string' } } },
    },
  },
};
