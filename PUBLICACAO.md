# Publicação no teste interno da Play Store

Cada versão é compilada, assinada e enviada para a faixa **Teste interno** por um workflow do GitHub Actions (`.github/workflows/play-interno.yml`). As chaves ficam como **secrets** do repositório e nunca aparecem no código.

## Como uma versão é publicada

- **Push com marcador:** qualquer push cujo commit tenha `[play-interno]` na mensagem dispara a publicação. Com `[rascunho]` junto, a versão é criada como rascunho no Play Console.
- **Pela interface:** em GitHub → *Actions* → *Publicar no teste interno* → *Run workflow*.
- **Numeração:** o `versionCode` é o número da execução do workflow, e o `versionName` é `1.0.<número>`.
- **Notas da versão:** edite `distribution/whatsnew/whatsnew-pt-BR` (até 500 caracteres).

O workflow roda os testes, gera o AAB, guarda o AAB como artefato da execução e, se a conta de serviço estiver configurada, envia para o teste interno.

## Configuração (uma vez só)

### 1. Secrets da chave de upload

Em GitHub → `paulasturmer/jogatina-app` → *Settings* → *Secrets and variables* → *Actions* → **New repository secret**, cadastre:

| Secret | Conteúdo |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | o arquivo `upload.jks` em base64 (uma linha) |
| `UPLOAD_KEYSTORE_PASSWORD` | senha do keystore |
| `UPLOAD_KEY_ALIAS` | `jogatina-upload` |
| `UPLOAD_KEY_PASSWORD` | senha da chave (a mesma do keystore) |

Guarde o `upload.jks` e as senhas num gerenciador de senhas. Com a *Assinatura de apps do Google Play*, a chave que assina o app para os usuários fica com o Google. Esta é só a chave de **upload**, e se ela se perder dá para pedir a troca no Play Console.

### 2. Criar o app no Play Console

1. Em [play.google.com/console](https://play.google.com/console), clique em **Criar app**:
   - nome **Jogatina**;
   - idioma padrão **Português (Brasil)**;
   - **App**, **Gratuito**;
   - aceite as declarações.
2. Em **Conteúdo do app** (menu *Política e programas*), preencha:
   - **Política de privacidade:** a URL pública de uma página com o texto de `docs/politica-de-privacidade.md` (pode ser Google Sites, GitHub Pages ou similar);
   - **Acesso ao app:** tudo disponível sem login;
   - **Anúncios:** não;
   - **Classificação de conteúdo:** questionário, categoria *Utilitário*;
   - **Público-alvo:** 18+ ou 13+;
   - **Segurança dos dados:** nenhum dado coletado ou compartilhado;
   - **Permissões de serviço em primeiro plano:** marque *Outro / Uso especial* e explique que o placar fica ativo com a tela bloqueada, recebendo pontos de controles remotos (SmartTag) e tocando sons e voz. Se pedirem um vídeo, grave a tela do placar com o celular bloqueado.
3. Em **Testar e lançar → Teste interno → Testadores**, crie uma lista de e-mails, que são as contas Google que vão instalar o app.

### 3. Primeiro envio (manual, exigência do Google)

A API da Play Store só funciona depois que o app tem uma versão enviada pelo próprio Play Console.

1. Com os secrets do passo 1 cadastrados, a primeira execução do workflow gera o AAB sem enviar (falta a conta de serviço).
2. Baixe o AAB em GitHub → *Actions* → a execução → *Artifacts* → `jogatina-<n>-aab` (vem dentro de um .zip).
3. No Play Console: **Teste interno → Criar nova versão**.
   - Aceite a **Assinatura de apps do Google Play**.
   - Envie o `app-release.aab`.
   - Clique em **Salvar → Revisar versão → Iniciar lançamento para teste interno**.
4. Copie o **link de participação** da aba *Testadores* e abra no celular de cada testador.

### 4. Conta de serviço (para o envio automático)

1. Em [console.cloud.google.com](https://console.cloud.google.com), no projeto **app-jogatina** (o mesmo do Firebase), ative a **Google Play Android Developer API**:
   - *APIs e serviços* → *Biblioteca* → pesquise "Google Play Android Developer API" → **Ativar**.
2. Crie a conta de serviço:
   - *IAM e administrador* → *Contas de serviço* → **Criar conta de serviço**, com nome `play-publisher` e sem papéis no projeto;
   - na conta criada, vá em *Chaves* → *Adicionar chave* → *Criar nova chave* → **JSON**, e baixe o arquivo.
3. No Play Console → **Usuários e permissões** → **Convidar novos usuários**:
   - e-mail: o da conta de serviço (`play-publisher@app-jogatina.iam.gserviceaccount.com`);
   - *Permissões do app* → adicione **Jogatina**;
   - marque **Ver informações do app** e **Lançar apps para faixas de teste**;
   - clique em **Convidar usuário**.
4. No GitHub, crie o secret **`PLAY_SERVICE_ACCOUNT_JSON`** colando o conteúdo inteiro do JSON.

A permissão da conta de serviço pode levar algumas horas para valer. Se o envio falhar com "The caller does not have permission", espere e tente de novo.

## Problemas comuns

| Mensagem | O que fazer |
|---|---|
| `Only releases with status draft may be created on draft app` | O app ainda não teve nenhuma versão lançada. Faça o passo 3, ou publique com `[rascunho]` e lance pelo Console. |
| `APK specifies a version code that has already been used` | Rode o workflow de novo: o número da execução sobe sozinho. |
| `Package not found: com.jogatina.app` | O app ainda não foi criado no Console, ou a conta de serviço não tem acesso a ele. |
