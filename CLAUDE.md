# Instruções para o Claude

## Teste cego de vinhos (`teste-cego-vinhos/`)

- App web publicado no Vercel (projeto `jogatina-app`, produção em https://jogatina-app-six.vercel.app).
- **Sempre que alterar algo em `teste-cego-vinhos/`, publique em produção sem perguntar**, depois de testar localmente:
  `python3 teste-cego-vinhos/deploy-vercel.py`
  O token do Vercel fica salvo no ambiente e o proxy o injeta em `api.vercel.com`. A CLI do Vercel não funciona com ele (é token de time), por isso o deploy é feito pela API REST.
- Teste local: `cd teste-cego-vinhos && node server.js` (dados em `data/db.json`).
- Em produção os dados ficam no Upstash Redis (`KV_REST_API_URL` / `KV_REST_API_TOKEN`, ou `UPSTASH_REDIS_REST_*`).
