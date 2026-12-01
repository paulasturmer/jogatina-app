// Teste cego de vinhos — servidor local sem dependências (Node 18+).
// Uso: node server.js   (porta via PORT, dados em DATA_FILE)
// No Vercel, a API roda em api/index.js e os arquivos de public/ são servidos estaticamente.
'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const { handle } = require('./lib/core');
const { createStore } = require('./lib/storage');

const PORT = Number(process.env.PORT) || 3000;
const PUBLIC_DIR = path.join(__dirname, 'public');
const store = createStore();

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0; const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > 512 * 1024) { reject(new Error('too large')); req.destroy(); return; }
      chunks.push(c);
    });
    req.on('end', () => {
      if (!chunks.length) return resolve({});
      try { resolve(JSON.parse(Buffer.concat(chunks).toString('utf8'))); } catch (e) { reject(e); }
    });
    req.on('error', reject);
  });
}

function sendJSON(res, status, obj) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(JSON.stringify(obj));
}

const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8', '.svg': 'image/svg+xml', '.png': 'image/png', '.ico': 'image/x-icon' };
function serveStatic(req, res, pathname) {
  let file = path.normalize(path.join(PUBLIC_DIR, pathname));
  if (!file.startsWith(PUBLIC_DIR)) { res.writeHead(403); return res.end(); }
  fs.stat(file, (err, st) => {
    // rotas da aplicação (/, /s/:id, /admin/:id) caem no index.html
    if (err || st.isDirectory()) file = path.join(PUBLIC_DIR, 'index.html');
    fs.readFile(file, (e, data) => {
      if (e) { res.writeHead(404); return res.end('Not found'); }
      res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-cache' });
      res.end(data);
    });
  });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://x');
  const parts = url.pathname.split('/').filter(Boolean);
  if (parts[0] !== 'api') return serveStatic(req, res, url.pathname);
  try {
    const body = ['POST', 'PUT'].includes(req.method) ? await readBody(req) : {};
    const r = await handle(store, {
      method: req.method, parts: parts.slice(1).map(decodeURIComponent),
      headers: req.headers, body, ip: req.socket.remoteAddress,
    });
    sendJSON(res, r.status, r.data);
  } catch (e) {
    sendJSON(res, 400, { error: 'Requisição inválida.' });
  }
});

server.listen(PORT, () => {
  console.log(`🍷 Teste cego de vinhos rodando em http://localhost:${PORT}  (dados: ${store.kind})`);
  const nets = require('os').networkInterfaces();
  for (const list of Object.values(nets)) for (const n of list || []) {
    if (n.family === 'IPv4' && !n.internal) console.log(`   Na mesma rede Wi-Fi: http://${n.address}:${PORT}`);
  }
});
