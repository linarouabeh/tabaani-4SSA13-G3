'use strict';
const { createRemoteJWKSet, jwtVerify } = require('jose');
const cfg = require('./config');
const jwks = createRemoteJWKSet(new URL(cfg.jwksUri));

module.exports = async function authenticate(req, res, next) {
  const [scheme, token] = (req.headers.authorization || '').split(' ');
  const deny = () => res.status(401).set('WWW-Authenticate', 'Bearer').json({ status: 401, title: 'Unauthorized' });
  if (scheme !== 'Bearer' || !token) return deny();
  try {
    const { payload } = await jwtVerify(token, jwks, { issuer: cfg.issuer, algorithms: ['RS256'], requiredClaims: ['exp', 'sub'] });
    req.auth = { token, roles: payload.realm_access?.roles || [] };
    next();
  } catch {
    deny();
  }
};
