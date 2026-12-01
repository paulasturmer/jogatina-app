# 🍷 Teste cego de vinhos

App web para degustação às cegas: o administrador cria uma sala, compartilha link + senha, cada participante avalia os vinhos (A, B, C…) no celular e o administrador acompanha tudo num painel.

Sem dependências: só precisa de **Node.js 18+**.

```bash
cd teste-cego-vinhos
node server.js
```

Abra `http://localhost:3000`. Os dados ficam em `data/db.json` (mude com `DATA_FILE=...`, porta com `PORT=...`).

## Como usar

1. **Administrador** abre a página inicial, escolhe o nº de vinhos (1 a 26), a senha (ou gera uma) e marca/edita as perguntas.
2. Ao criar, cai no **painel**. Use *Copiar convite* / *WhatsApp* para mandar link + senha ao grupo.
   Guarde o *link de administrador* (com `#t=`) para abrir o painel em outro aparelho, e não o compartilhe.
3. **Participantes** abrem o link, digitam nome + senha e avaliam vinho por vinho. As respostas são salvas automaticamente; no fim tocam em *Enviar avaliação*. Quem trocar de celular entra com o mesmo nome e continua de onde parou.
4. No painel:
   - **Por pessoa**: tabela de cada participante (status enviado/em andamento, comentários, exportar CSV).
   - **Por vinho**: nota média, votos de preferido/pior, preço estimado, uva e país mais votados, comentários.
   - **Gabarito & ranking**: preencha o que era cada vinho e veja quem acertou mais (uva 3 pts, faixa de preço exata 2 pts / errou por um $ 1 pt, país 2 pts).
   - **Encerrar avaliações** trava as respostas (pode reabrir).

### Perguntas padrão
Uva · Preço ($ a $$$$$) · Nota 1–10 · Preferido (só um) · Pior de todos (só um) · País · Corpo · Aromas · Compraria? · Comentários.
Desligadas por padrão: Taninos, Acidez, Idade/safra. Dá para criar perguntas novas (escolha única/múltipla, escala 1–5, nota, sim/não, texto).

## Publicar no Vercel

1. Em [vercel.com/new](https://vercel.com/new), importe o repositório do GitHub.
2. Em **Root Directory**, escolha `teste-cego-vinhos`. Framework: **Other**. Não precisa de build command.
3. Clique em **Deploy**.
4. No projeto, abra a aba **Storage**, escolha **Create Database** e depois **Upstash for Redis** (plano grátis), e conecte ao projeto.
   Isso cria as variáveis `KV_REST_API_URL` e `KV_REST_API_TOKEN`.
5. Em **Deployments**, clique em **Redeploy** para que a API passe a enxergar o banco.

O Vercel só publica em produção o branch de produção (normalmente `main`). Para publicar outro branch, mude em
*Settings → Git → Production Branch*. Os deploys de *preview* pedem login no Vercel por padrão, e os participantes não conseguiriam entrar.

No Vercel as salas ficam no Redis e expiram depois de 90 dias. Localmente, sem essas variáveis, os dados ficam em `data/db.json`.

## Outras formas de deixar acessível

- **Mesma rede Wi-Fi (mais simples na sexta):** rode no notebook; o terminal mostra `http://192.168.x.x:3000`. É esse endereço que vai no convite. Abra o painel por esse mesmo endereço para o link sair certo.
- **Pela internet, sem configurar nada:** com o servidor rodando, `npx localtunnel --port 3000` ou `cloudflared tunnel --url http://localhost:3000` gera uma URL pública temporária.
- **Outras hospedagens com Node (Render, Railway, Fly.io…):** comando de start `node server.js`, diretório `teste-cego-vinhos`. Em planos sem disco persistente os dados somem quando o serviço reinicia. Para uma noite de degustação isso não costuma ser problema, mas exporte o CSV no fim.
