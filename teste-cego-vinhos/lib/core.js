// Lógica da API, independente de onde roda (servidor local ou Vercel).
'use strict';

const crypto = require('crypto');

const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('');
const QUESTION_TYPES = ['choice', 'multi', 'price', 'score', 'scale', 'yesno', 'text'];
const id = (n = 8) => crypto.randomBytes(n).toString('base64url').slice(0, n);
const token = () => crypto.randomBytes(18).toString('base64url');
const norm = (s) => String(s || '').trim().toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');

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

function adminRoom(room, participants) {
  return {
    ...publicRoom(room),
    password: room.password,
    wines: room.wines,
    createdAt: room.createdAt,
    participants: participants.map((p) => ({
      id: p.id, name: p.name, answers: p.answers, submittedAt: p.submittedAt,
      updatedAt: p.updatedAt, joinedAt: p.joinedAt,
    })).sort((a, b) => a.joinedAt - b.joinedAt),
  };
}

// tentativas de senha por IP+sala (proteção simples contra força bruta; por instância)
const attempts = new Map();
function tooManyAttempts(key) {
  const now = Date.now();
  const a = (attempts.get(key) || []).filter((t) => now - t < 60_000);
  attempts.set(key, a);
  return a.length >= 15;
}
function recordAttempt(key) { (attempts.get(key) || attempts.set(key, []).get(key)).push(Date.now()); }

const ok = (status, data) => ({ status, data });
const fail = (status, error) => ({ status, data: { error } });

/**
 * Trata uma chamada à API.
 * @param store  armazenamento (ver lib/storage.js)
 * @param req    { method, parts: string[], headers, body, ip }
 */
async function handle(store, { method, parts, headers, body, ip }) {
  const b = body || {};

  // POST /rooms
  if (parts.length === 1 && parts[0] === 'rooms' && method === 'POST') {
    const numWines = Math.max(1, Math.min(26, parseInt(b.numWines, 10) || 0));
    const questions = sanitizeQuestions(b.questions);
    if (!questions.length) return fail(400, 'Configure ao menos uma pergunta.');
    const password = String(b.password || '').trim().slice(0, 40);
    if (password.length < 3) return fail(400, 'A senha precisa ter ao menos 3 caracteres.');
    let rid; do { rid = id(7); } while (await store.getRoom(rid));
    const room = {
      id: rid,
      name: String(b.name || 'Teste cego de vinhos').trim().slice(0, 80) || 'Teste cego de vinhos',
      numWines, questions, password,
      adminToken: token(),
      status: 'open',
      wines: Object.fromEntries(LETTERS.slice(0, numWines).map((L) => [L, {}])),
      createdAt: Date.now(),
    };
    await store.saveRoom(room);
    return ok(201, { id: rid, adminToken: room.adminToken });
  }

  if (parts[0] !== 'rooms' || !parts[1]) return fail(404, 'Não encontrado');
  const room = await store.getRoom(parts[1]);
  if (!room) return fail(404, 'Sala não encontrada. Confira o link.');
  const sub = parts[2];

  // GET /rooms/:id  (informação mínima para a tela de entrada)
  if (!sub && method === 'GET') {
    return ok(200, { id: room.id, name: room.name, numWines: room.numWines, status: room.status });
  }

  // POST /rooms/:id/join
  if (sub === 'join' && method === 'POST') {
    const key = (ip || '') + '|' + room.id;
    if (tooManyAttempts(key)) return fail(429, 'Muitas tentativas. Espere um minuto.');
    if (norm(b.password) !== norm(room.password)) {
      recordAttempt(key);
      return fail(401, 'Senha incorreta.');
    }
    const name = String(b.name || '').trim().replace(/\s+/g, ' ').slice(0, 40);
    if (!name) return fail(400, 'Informe seu nome.');
    // mesmo nome = mesma pessoa (permite trocar de celular sem perder respostas)
    const all = await store.listParticipants(room.id);
    let p = all.find((x) => norm(x.name) === norm(name));
    if (!p) {
      if (room.status !== 'open') return fail(403, 'A sala está fechada para novos participantes.');
      p = { id: id(8), name, token: token(), answers: {}, submittedAt: null, updatedAt: Date.now(), joinedAt: Date.now() };
      await store.saveParticipant(room.id, p);
    }
    return ok(200, { participantId: p.id, token: p.token, name: p.name });
  }

  // /rooms/:id/me  (participante)
  if (sub === 'me') {
    const pid = headers['x-participant'];
    const p = pid && await store.getParticipant(room.id, String(pid));
    if (!p || !safeEqual(p.token, headers['x-token'])) return fail(401, 'Entre novamente na sala.');
    if (method === 'GET') {
      return ok(200, { room: publicRoom(room), me: { id: p.id, name: p.name, answers: p.answers, submittedAt: p.submittedAt } });
    }
    if (method === 'PUT') {
      if (room.status !== 'open') return fail(403, 'A sala foi encerrada pelo administrador.');
      p.answers = sanitizeAnswers(room, b.answers);
      p.updatedAt = Date.now();
      if (b.submit) p.submittedAt = Date.now();
      await store.saveParticipant(room.id, p);
      return ok(200, { ok: true, answers: p.answers, submittedAt: p.submittedAt });
    }
  }

  // /rooms/:id/admin
  if (sub === 'admin') {
    if (!safeEqual(room.adminToken, headers['x-admin'])) return fail(401, 'Acesso de administrador inválido.');
    if (method === 'GET') return ok(200, adminRoom(room, await store.listParticipants(room.id)));
    if (method === 'PUT') {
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
      await store.saveRoom(room);
      return ok(200, adminRoom(room, await store.listParticipants(room.id)));
    }
    if (method === 'DELETE' && parts[3]) {
      await store.deleteParticipant(room.id, parts[3]);
      return ok(200, adminRoom(room, await store.listParticipants(room.id)));
    }
  }
  return fail(404, 'Não encontrado');
}

module.exports = { handle };
