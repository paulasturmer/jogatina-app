// Teste cego de vinhos — servidor sem dependências (Node 18+).
// Uso: node server.js   (porta via PORT, dados em DATA_FILE)
'use strict';

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const PORT = Number(process.env.PORT) || 3000;
const DATA_FILE = process.env.DATA_FILE || path.join(__dirname, 'data', 'db.json');
const PUBLIC_DIR = path.join(__dirname, 'public');

// ---------- persistência ----------
let db = { rooms: {} };
try {
  db = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
  if (!db.rooms) db.rooms = {};
} catch (_) { /* primeiro uso */ }

let saveTimer = null;
function save() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => {
    fs.mkdirSync(path.dirname(DATA_FILE), { recursive: true });
    const tmp = DATA_FILE + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify(db, null, 1));
    fs.renameSync(tmp, DATA_FILE);
  }, 150);
}

// ---------- utilitários ----------
const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('');
const id = (n = 8) => crypto.randomBytes(n).toString('base64url').slice(0, n);
const token = () => crypto.randomBytes(18).toString('base64url');
const norm = (s) => String(s || '').trim().toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
const QUESTION_TYPES = ['choice', 'multi', 'price', 'score', 'scale', 'yesno', 'text'];

function safeEqual(a, b) {
  const x = Buffer.from(String(a || '')), y = Buffer.from(String(b || ''));
  return x.length === y.length && crypto.timingSafeEqual(x, y);
}

function sanitizeQuestions(list) {
  if (!Array.isArray(list)) return [];
  return list.slice(0, 40).map((q) => {
    const type = QUESTION_TYPES.includes(q.type) ? q.type : 'text';
    const out = {
      id: String(q.id || id(6)).slice(0, 24),
      type,
      label: String(q.label || 'Pergunta').slice(0, 120),
      required: !!q.required,
    };
    if (q.hint) out.hint = String(q.hint).slice(0, 200);
    if (q.key) out.key = String(q.key).slice(0, 24);
    if (type === 'choice' || type === 'multi') {
      out.options = (Array.isArray(q.options) ? q.options : [])
        .map((o) => String(o).trim().slice(0, 60)).filter(Boolean).slice(0, 60);
    }
    if (type === 'yesno') out.unique = !!q.unique;
    if (type === 'scale') {
      out.min = String(q.min || '').slice(0, 30);
      out.max = String(q.max || '').slice(0, 30);
    }
    return out;
  }).filter((q) => q.label);
}

function sanitizeAnswers(room, answers) {
  const out = {};
  const letters = LETTERS.slice(0, room.numWines);
  for (const L of letters) {
    const src = (answers && answers[L]) || {};
    const dst = {};
    for (const q of room.questions) {
      const v = src[q.id];
      if (v === undefined || v === null || v === '') continue;
      switch (q.type) {
        case 'choice': if (q.options.includes(v)) dst[q.id] = v; break;
        case 'multi': if (Array.isArray(v)) dst[q.id] = v.filter((x) => q.options.includes(x)); break;
        case 'price': { const n = Number(v); if (n >= 1 && n <= 5) dst[q.id] = Math.round(n); break; }
        case 'scale': { const n = Number(v); if (n >= 1 && n <= 5) dst[q.id] = Math.round(n); break; }
        case 'score': { const n = Number(v); if (n >= 0 && n <= 10) dst[q.id] = Math.round(n * 2) / 2; break; }
        case 'yesno': if (v === true || v === false) dst[q.id] = v; break;
        case 'text': dst[q.id] = String(v).slice(0, 1000); break;
      }
    }
    out[L] = dst;
  }
  // perguntas "única" (ex.: Preferido / Pior): no máximo um "Sim"
  for (const q of room.questions) {
    if (q.type !== 'yesno' || !q.unique) continue;
    let seen = false;
    for (const L of letters) {
      if (out[L][q.id] === true) { if (seen) out[L][q.id] = false; seen = true; }
    }
  }
  return out;
}

function publicRoom(room) {
  return {
    id: room.id, name: room.name, numWines: room.numWines,
    letters: LETTERS.slice(0, room.numWines), questions: room.questions, status: room.status,
  };
}

function adminRoom(room) {
  return {
    ...publicRoom(room),
    password: room.password,
    wines: room.wines,
    createdAt: room.createdAt,
    participants: Object.values(room.participants).map((p) => ({
      id: p.id, name: p.name, answers: p.answers, submittedAt: p.submittedAt,
      updatedAt: p.updatedAt, joinedAt: p.joinedAt,
    })).sort((a, b) => a.joinedAt - b.joinedAt),
  };
}

function sendJSON(res, status, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store' });
  res.end(body);
}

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

// tentativas de senha por IP+sala (proteção simples contra força bruta)
const attempts = new Map();
function tooManyAttempts(key) {
  const now = Date.now();
  const a = (attempts.get(key) || []).filter((t) => now - t < 60_000);
  attempts.set(key, a);
  return a.length >= 15;
}
function recordAttempt(key) { (attempts.get(key) || attempts.set(key, []).get(key)).push(Date.now()); }

// ---------- API ----------
async function api(req, res, parts) {
  const method = req.method;
  // POST /api/rooms
  if (parts.length === 1 && parts[0] === 'rooms' && method === 'POST') {
    const b = await readBody(req);
    const numWines = Math.max(1, Math.min(26, parseInt(b.numWines, 10) || 0));
    const questions = sanitizeQuestions(b.questions);
    if (!questions.length) return sendJSON(res, 400, { error: 'Configure ao menos uma pergunta.' });
    const password = String(b.password || '').trim().slice(0, 40);
    if (password.length < 3) return sendJSON(res, 400, { error: 'A senha precisa ter ao menos 3 caracteres.' });
    let rid; do { rid = id(7); } while (db.rooms[rid]);
    const room = {
      id: rid,
      name: String(b.name || 'Teste cego de vinhos').trim().slice(0, 80) || 'Teste cego de vinhos',
      numWines, questions, password,
      adminToken: token(),
      status: 'open',
      wines: Object.fromEntries(LETTERS.slice(0, numWines).map((L) => [L, {}])),
      participants: {},
      createdAt: Date.now(),
    };
    db.rooms[rid] = room; save();
    return sendJSON(res, 201, { id: rid, adminToken: room.adminToken });
  }

  if (parts[0] !== 'rooms' || !parts[1]) return sendJSON(res, 404, { error: 'Não encontrado' });
  const room = db.rooms[parts[1]];
  if (!room) return sendJSON(res, 404, { error: 'Sala não encontrada. Confira o link.' });
  const sub = parts[2];

  // GET /api/rooms/:id  (informação mínima para a tela de entrada)
  if (!sub && method === 'GET') {
    return sendJSON(res, 200, { id: room.id, name: room.name, numWines: room.numWines, status: room.status });
  }

  // POST /api/rooms/:id/join
  if (sub === 'join' && method === 'POST') {
    const ip = req.socket.remoteAddress || '';
    const key = ip + '|' + room.id;
    if (tooManyAttempts(key)) return sendJSON(res, 429, { error: 'Muitas tentativas. Espere um minuto.' });
    const b = await readBody(req);
    if (norm(b.password) !== norm(room.password)) {
      recordAttempt(key);
      return sendJSON(res, 401, { error: 'Senha incorreta.' });
    }
    const name = String(b.name || '').trim().replace(/\s+/g, ' ').slice(0, 40);
    if (!name) return sendJSON(res, 400, { error: 'Informe seu nome.' });
    // mesmo nome = mesma pessoa (permite trocar de celular sem perder respostas)
    let p = Object.values(room.participants).find((x) => norm(x.name) === norm(name));
    if (!p) {
      if (room.status !== 'open') return sendJSON(res, 403, { error: 'A sala está fechada para novos participantes.' });
      p = { id: id(8), name, token: token(), answers: {}, submittedAt: null, updatedAt: Date.now(), joinedAt: Date.now() };
      room.participants[p.id] = p; save();
    }
    return sendJSON(res, 200, { participantId: p.id, token: p.token, name: p.name });
  }

  // /api/rooms/:id/me  (participante)
  if (sub === 'me') {
    const pid = req.headers['x-participant'];
    const p = pid && room.participants[pid];
    if (!p || !safeEqual(p.token, req.headers['x-token'])) return sendJSON(res, 401, { error: 'Entre novamente na sala.' });
    if (method === 'GET') {
      return sendJSON(res, 200, { room: publicRoom(room), me: { id: p.id, name: p.name, answers: p.answers, submittedAt: p.submittedAt } });
    }
    if (method === 'PUT') {
      if (room.status !== 'open') return sendJSON(res, 403, { error: 'A sala foi encerrada pelo administrador.' });
      const b = await readBody(req);
      p.answers = sanitizeAnswers(room, b.answers);
      p.updatedAt = Date.now();
      if (b.submit) p.submittedAt = Date.now();
      save();
      return sendJSON(res, 200, { ok: true, answers: p.answers, submittedAt: p.submittedAt });
    }
  }

  // /api/rooms/:id/admin
  if (sub === 'admin') {
    if (!safeEqual(room.adminToken, req.headers['x-admin'])) return sendJSON(res, 401, { error: 'Acesso de administrador inválido.' });
    if (method === 'GET') return sendJSON(res, 200, adminRoom(room));
    if (method === 'PUT') {
      const b = await readBody(req);
      if (b.status === 'open' || b.status === 'closed') room.status = b.status;
      if (typeof b.password === 'string' && b.password.trim().length >= 3) room.password = b.password.trim().slice(0, 40);
      if (typeof b.name === 'string' && b.name.trim()) room.name = b.name.trim().slice(0, 80);
      if (b.wines && typeof b.wines === 'object') {
        for (const L of LETTERS.slice(0, room.numWines)) {
          const w = b.wines[L] || {};
          room.wines[L] = {
            label: String(w.label || '').slice(0, 120),
            grape: String(w.grape || '').slice(0, 60),
            country: String(w.country || '').slice(0, 60),
            price: [1, 2, 3, 4, 5].includes(Number(w.price)) ? Number(w.price) : null,
            paid: String(w.paid || '').slice(0, 30),
          };
        }
      }
      save();
      return sendJSON(res, 200, adminRoom(room));
    }
    if (method === 'DELETE' && parts[3]) {
      delete room.participants[parts[3]]; save();
      return sendJSON(res, 200, adminRoom(room));
    }
  }
  return sendJSON(res, 404, { error: 'Não encontrado' });
}

// ---------- estáticos ----------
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
  if (parts[0] === 'api') {
    try { await api(req, res, parts.slice(1).map(decodeURIComponent)); }
    catch (e) { sendJSON(res, 400, { error: 'Requisição inválida.' }); }
    return;
  }
  serveStatic(req, res, url.pathname);
});

server.listen(PORT, () => {
  console.log(`🍷 Teste cego de vinhos rodando em http://localhost:${PORT}`);
  const nets = require('os').networkInterfaces();
  for (const list of Object.values(nets)) for (const n of list || []) {
    if (n.family === 'IPv4' && !n.internal) console.log(`   Na mesma rede Wi-Fi: http://${n.address}:${PORT}`);
  }
});
