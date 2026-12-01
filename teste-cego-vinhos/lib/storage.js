// Armazenamento: Redis (Upstash, via REST) quando configurado; senão, arquivo JSON local.
'use strict';

const fs = require('fs');
const path = require('path');

// ---------- Upstash Redis (Vercel) ----------
// A integração "Upstash for Redis" do Vercel cria KV_REST_API_URL / KV_REST_API_TOKEN
// (ou UPSTASH_REDIS_REST_URL / UPSTASH_REDIS_REST_TOKEN, dependendo da versão).
function redisStore(url, tok) {
  const TTL = 60 * 60 * 24 * 90; // salas expiram em 90 dias
  async function cmd(...args) {
    const res = await fetch(url, {
      method: 'POST',
      headers: { Authorization: 'Bearer ' + tok, 'Content-Type': 'application/json' },
      body: JSON.stringify(args),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok || data.error) throw new Error('Redis: ' + (data.error || res.status));
    return data.result;
  }
  const rk = (id) => 'wine:room:' + id;
  const pk = (id) => 'wine:room:' + id + ':people';
  const parse = (s) => (s ? JSON.parse(s) : null);
  return {
    kind: 'redis',
    async getRoom(id) { return parse(await cmd('GET', rk(id))); },
    async saveRoom(room) { await cmd('SET', rk(room.id), JSON.stringify(room), 'EX', TTL); },
    async listParticipants(id) {
      const flat = (await cmd('HGETALL', pk(id))) || [];
      const out = [];
      for (let i = 1; i < flat.length; i += 2) out.push(JSON.parse(flat[i]));
      return out;
    },
    async getParticipant(id, pid) { return parse(await cmd('HGET', pk(id), pid)); },
    async saveParticipant(id, p) {
      await cmd('HSET', pk(id), p.id, JSON.stringify(p));
      await cmd('EXPIRE', pk(id), TTL);
    },
    async deleteParticipant(id, pid) { await cmd('HDEL', pk(id), pid); },
  };
}

// ---------- arquivo JSON (uso local) ----------
function fileStore(file) {
  let db = { rooms: {}, people: {} };
  try { db = { ...db, ...JSON.parse(fs.readFileSync(file, 'utf8')) }; } catch (_) { /* primeiro uso */ }
  let timer = null;
  const persist = () => {
    clearTimeout(timer);
    timer = setTimeout(() => {
      fs.mkdirSync(path.dirname(file), { recursive: true });
      fs.writeFileSync(file + '.tmp', JSON.stringify(db, null, 1));
      fs.renameSync(file + '.tmp', file);
    }, 150);
  };
  const clone = (x) => (x ? JSON.parse(JSON.stringify(x)) : null);
  return {
    kind: 'file',
    async getRoom(id) { return clone(db.rooms[id]); },
    async saveRoom(room) { db.rooms[room.id] = clone(room); persist(); },
    async listParticipants(id) { return Object.values(db.people[id] || {}).map(clone); },
    async getParticipant(id, pid) { return clone((db.people[id] || {})[pid]); },
    async saveParticipant(id, p) { (db.people[id] = db.people[id] || {})[p.id] = clone(p); persist(); },
    async deleteParticipant(id, pid) { if (db.people[id]) delete db.people[id][pid]; persist(); },
  };
}

function createStore() {
  const url = process.env.KV_REST_API_URL || process.env.UPSTASH_REDIS_REST_URL;
  const tok = process.env.KV_REST_API_TOKEN || process.env.UPSTASH_REDIS_REST_TOKEN;
  if (url && tok) return redisStore(url, tok);
  if (process.env.VERCEL) return null; // no Vercel o disco não persiste: exige Redis
  return fileStore(process.env.DATA_FILE || path.join(__dirname, '..', 'data', 'db.json'));
}

module.exports = { createStore };
