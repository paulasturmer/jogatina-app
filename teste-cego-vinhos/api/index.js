// Função serverless do Vercel: todas as rotas /api/* chegam aqui (ver vercel.json).
'use strict';

const { handle } = require('../lib/core');
const { createStore } = require('../lib/storage');

const store = createStore();

function readBody(req) {
  if (req.body !== undefined) {
    if (typeof req.body === 'string') { try { return Promise.resolve(JSON.parse(req.body)); } catch (_) { return Promise.resolve({}); } }
    return Promise.resolve(req.body || {});
  }
  return new Promise((resolve) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => { try { resolve(chunks.length ? JSON.parse(Buffer.concat(chunks).toString('utf8')) : {}); } catch (_) { resolve({}); } });
    req.on('error', () => resolve({}));
  });
}

module.exports = async (req, res) => {
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');
  if (!store) {
    res.statusCode = 500;
    return res.end(JSON.stringify({ error: 'Banco de dados não configurado: adicione o Upstash Redis ao projeto no Vercel (aba Storage) e faça um novo deploy.' }));
  }
  try {
    const url = new URL(req.url, 'http://x');
    const p = url.searchParams.get('p') || url.pathname.replace(/^\/api\/?/, '');
    const parts = p.split('/').filter(Boolean).map(decodeURIComponent);
    const body = ['POST', 'PUT'].includes(req.method) ? await readBody(req) : {};
    const ip = String(req.headers['x-forwarded-for'] || '').split(',')[0].trim();
    const r = await handle(store, { method: req.method, parts, headers: req.headers, body, ip });
    res.statusCode = r.status;
    res.end(JSON.stringify(r.data));
  } catch (e) {
    console.error(e);
    res.statusCode = 500;
    res.end(JSON.stringify({ error: 'Erro no servidor. Tente de novo.' }));
  }
};
