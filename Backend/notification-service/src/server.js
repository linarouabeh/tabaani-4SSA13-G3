'use strict';
const os = require('os');
const { Eureka } = require('eureka-js-client');
const cfg = require('./config');
const db = require('./db');
const clients = require('./clients');
const messaging = require('./messaging');
const app = require('./app');

const APP = 'NOTIFICATION-SERVICE';

function registerEureka() {
  const host = process.env.HOSTNAME_OVERRIDE || os.hostname();
  const client = new Eureka({
    instance: {
      app: APP, instanceId: `${APP}:${host}:${cfg.port}`, hostName: host, ipAddr: host,
      port: { $: cfg.port, '@enabled': true }, vipAddress: APP.toLowerCase(),
      statusPageUrl: `http://${host}:${cfg.port}/actuator/info`, healthCheckUrl: `http://${host}:${cfg.port}/actuator/health`,
      dataCenterInfo: { '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo', name: 'MyOwn' },
    },
    eureka: { serviceUrls: { default: cfg.eurekaUrls.map((u) => u.replace(/\/?$/, '/') + 'apps/') }, registryFetchInterval: 10000, maxRetries: 10 },
  });
  client.logger.level('warn');
  client.start((err) => err && console.error(`[eureka] ${err.message || err}`));
  clients.setEureka(client);
  return client;
}

(async () => {
  for (;;) {
    try { await db.init(); break; } catch (e) {
      console.warn(`[db] indisponible (${e.code || e.message}), nouvel essai dans 3 s`);
      await new Promise((r) => setTimeout(r, 3000));
    }
  }
  const server = app.listen(cfg.port, () => console.log(`[${APP}] HTTP :${cfg.port}`));
  messaging.connect();
  const eureka = cfg.eurekaEnabled ? registerEureka() : null;
  const stop = async () => {
    setTimeout(() => process.exit(0), 5000).unref();
    server.close();
    await messaging.close().catch(() => {});
    await db.close().catch(() => {});
    if (eureka) eureka.stop(() => process.exit(0)); else process.exit(0);
  };
  process.on('SIGINT', stop);
  process.on('SIGTERM', stop);
})();
