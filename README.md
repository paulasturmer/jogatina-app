# Jogatina

<img src="docs/logo-512.png" width="120" alt="Logo do Jogatina">

App Android nativo (Kotlin + Jetpack Compose) de placar para **pickleball** e **beach tennis**, pensado para celulares Samsung Galaxy e controlável por duas **Galaxy SmartTag2** (uma por time). A interface está em português do Brasil.

## Funcionalidades

- **Beach tennis (esporte principal):** pontos 0/15/30/40/game, com **vantagem** ou **ponto de ouro**. Sets de 6 games com diferença de 2 e tie-break em 6-6 (até 7, com diferença de 2). Partidas de 1, 3 ou 5 sets; o padrão é **set único**.
- **Pickleball (rally scoring):** todo rally vale ponto. Sets de 11, 15 ou 21 pontos com diferença mínima de 2 e sem teto (21-20 continua, 23-21 fecha). Partidas de 1, 3 ou 5 sets. No set decisivo há aviso opcional de troca de lado na metade do alvo (11, 8 ou 6 pontos), com som e aviso na tela.
- **Saque:** no início da partida o app pergunta quem saca. Depois o saque é controlado sozinho e aparece no chip **SAQUE** e com ● na notificação. Tocar no chip permite corrigir quem começou.
  - Beach tennis: alterna a cada game. No tie-break, o primeiro ponto é de um time e depois alterna a cada 2 pontos. Quem começou o tie-break recebe o primeiro game do set seguinte.
  - Pickleball (rally scoring): saca quem venceu o rally. A cada set, começa o time que recebeu no set anterior.
- **Placar grande:** pontos, games, sets ganhos e histórico dos sets anteriores. Funciona em retrato e paisagem.
- **Botões:** +1 por time (tocar em qualquer parte da metade também marca), −1 (desfaz o último ponto *daquele* time), **Desfazer último** (pilha ilimitada) e **Reiniciar**.
- **Nomes dos times:** "Time 1" e "Time 2" por padrão. Toque no nome, na tela inicial ou no placar, para renomear. O nome fica salvo e aparece no placar, na notificação e na fala.
- **Inverter lados:** troca esquerda/direita só na tela. Não mexe na pontuação, nas tags nem na pilha de desfazer, e a escolha fica salva. Há também a opção *"Inverter lados automaticamente ao fim de cada set"*.
- **Sons:**
  - um som discreto a cada ponto (desligável);
  - um som curto + vibração no fim de cada set;
  - uma fanfarra mais longa no fim da partida.
  - Depois do som, a fala anuncia o resultado, por exemplo *"Set para Time 1, 21 a 18. Sets: 1 a 0."*
  - Desfazer não toca som. Se o ponto final de um set for desfeito e marcado de novo, o som toca de novo.
- **Mudo:** o botão 🔊/🔇 na pílula central do placar silencia todos os sons e a fala. A vibração segue a configuração própria.
- **Fala (TextToSpeech pt-BR):** depois de cada ponto, fala só os números, primeiro de quem saca e depois de quem recebe (ex.: "15, 30"). Fins de game e de set são anunciados com o nome do time. Pode ser desligada.
- **Tela sempre acesa** no placar. O placar também aparece sobre a tela de bloqueio.
- **Serviço em primeiro plano:** durante a partida, uma notificação mostra o placar com os botões **+1 Time 1**, **+1 Time 2** e **Desfazer**. O app continua funcionando (som, fala e tags) com o celular no bolso e a tela bloqueada.
- **Estado salvo:** se o sistema fechar o app, a partida volta exatamente de onde parou.
- **Modo debug:** os botões "Tag 1 clique", "Tag 1 segurar", "Tag 2 clique" e "Tag 2 segurar" simulam as SmartTags.

## Visual

- **Placar:** metades de cor sólida de ponta a ponta, uma por time, separadas por um filete branco.
  - Número grande em negrito e nome em peso leve.
  - Sets e games aparecem em "chips" translúcidos.
  - Tocar em qualquer parte da metade marca +1.
- **Pílula de ações na divisa:** desfazer, inverter lados, mudo e reiniciar.
- **Cor de cada time:** escolha entre 12 cores (amostras circulares) na tela inicial ou nas configurações. Padrão: índigo e coral.
- **Configurações:** cartões agrupados, com tema **Sistema / Claro / Escuro**.
- **Logo:** o placar "2 · 1" sobre as cores dos dois times, com a rede e a bolinha. O ícone adaptativo fica em `res/drawable/ic_launcher_*`, também em versão monocromática para ícones temáticos. O original está em `docs/logo.svg`.

<img src="docs/screenshots/placar_beach_tennis_paisagem.png" width="520" alt="Placar em paisagem">
<img src="docs/screenshots/tela_inicial.png" width="160" alt="Tela inicial">
<img src="docs/screenshots/configuracoes_escuro.png" width="160" alt="Configurações no tema escuro">

## Estrutura

```
domain/   Módulo Kotlin puro (sem Android): regras e testes
  Core.kt          Team, ScoreState, ScoreEvent, interface ScoringEngine
  Pickleball.kt    PickleballRules / PickleballEngine
  BeachTennis.kt   BeachTennisRules / BeachTennisEngine
  Match.kt         Partida = regras + sequência de pontos (desfazer = reaplicar)
  Session.kt       Comandos → eventos → Feedback (som, fala, avisos)
  Announcer.kt     Textos falados em pt-BR
  Input.kt         InputSource, TagEvent (clique/segurar → comando), parser das mensagens
app/
  data/            Configurações e partida salvas (DataStore), integração SmartThings
  feedback/        Sons sintetizados, vibração e TextToSpeech
  input/           Fontes de entrada: tela e simulação das tags
  service/         ScoreboardService (serviço em primeiro plano + notificação)
  ui/              Telas em Compose (inicial, placar, configurações, SmartThings)
  GameController   Recebe comandos de todas as fontes, publica o estado e salva
```

**Para adicionar um esporte:** crie um `MatchRules`, um `ScoreState` e um `ScoringEngine` no `domain`, registre o motor em `ScoringEngines.forRules` e adicione as opções em `AppSettings.rulesFor` e na tela inicial. Placar, notificação, sons e tags funcionam sem outras mudanças.

## Como compilar

Requisitos: **JDK 17 ou mais novo** e o **Android SDK** com a plataforma 36. O Android Studio já traz os dois.

- **Android Studio:** *File → Open* → selecione a pasta do projeto → espere o Gradle sincronizar → *Run ▶*.
- **Linha de comando** (o `local.properties` precisa ter `sdk.dir=/caminho/do/Android/Sdk`, ou defina `ANDROID_HOME`):

```bash
./gradlew :app:assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/app-debug.apk`.

`./gradlew :app:assembleRelease` gera um APK otimizado, assinado com a chave de debug (só serve para instalação manual, não para a Play Store).

Versões: minSdk 26 (Android 8), compileSdk/targetSdk 36 (Android 16), AGP 8.13, Kotlin 2.2, Compose BOM 2025.11.

> O projeto inclui o `app/google-services.json` do projeto Firebase `app-jogatina` (pacote `com.jogatina.app`) e o plugin `google-services`. Nenhum SDK do Firebase é usado por enquanto. Basta adicionar as dependências quando quiser usar Analytics, Crashlytics etc.

## Publicação no teste interno

Um workflow do GitHub Actions compila, assina e envia cada versão para a faixa **Teste interno** da Play Store. Ele dispara em commits com `[play-interno]` na mensagem. A configuração está em [PUBLICACAO.md](PUBLICACAO.md).

## Como instalar o APK no Galaxy

1. No celular, ative as **Opções do desenvolvedor**: *Configurações → Sobre o telefone → Informações do software →* toque 7 vezes em *Número de compilação*.
2. Ative a **Depuração USB** em *Configurações → Opções do desenvolvedor*.
3. Conecte o celular no computador e rode:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Sem computador: copie o APK para o celular, abra pelo app *Meus Arquivos* e permita *"Instalar apps desconhecidos"* para ele.

**Na primeira partida:**
- Permita as **notificações** quando o app pedir. É por elas que o placar aparece na tela bloqueada.
- Vá em *Configurações → Apps → Jogatina → Bateria* e escolha **Sem restrições**. Faça o mesmo com o app **SmartThings** se for usar as tags. Na One UI, isso evita que o sistema "adormeça" o app.

## SmartTag2: como funciona e por que desse jeito

O que a pesquisa mostrou (dezembro de 2026):

- A SmartTag2 **não expõe o botão por Bluetooth** para apps de terceiros. O clique só é visto pelo app SmartThings, que executa as ações configuradas na página da tag (*Botão → Pressionar / Pressionar e segurar*). O clique duplo é reservado para "encontrar meu celular".
- O botão da tag **não pode ser usado como condição "Se" em uma Rotina comum**. Ele só dispara as ações da própria página da tag. Por isso a solução da comunidade é ligar um **interruptor virtual** como ponte.
- A API REST tem a capacidade `tag.tagButton`, mas relatos indicam que ela só se atualiza se houver uma ação configurada no botão, e não há documentação oficial estável.
- Os **Personal Access Tokens** do SmartThings criados desde o fim de 2024 **expiram em 24 horas**. A alternativa (OAuth com refresh token) exige registrar um app na SmartThings Developer Workspace/CLI.

**Abordagem escolhida (recomendada): botão da tag → interruptor virtual → Rotina "Notificar membros" → o app lê a notificação.**

- Não precisa de token, então não expira.
- Funciona com a tela bloqueada, porque a notificação "acorda" o app.
- O app reconhece a mensagem, aplica o ponto e remove a notificação.
- A latência é de cerca de 1 a 3 segundos, porque o evento passa pela nuvem da Samsung. Precisa de internet no celular.

Também há a **alternativa por API REST** (consulta periódica com token), descrita mais abaixo.

### Passo a passo (modo Notificações, recomendado)

**1) Crie 4 interruptores virtuais.** Exemplos de nomes:

| Interruptor | Usado por |
|---|---|
| `Jogatina T1 Clique` | Tag 1, pressionar |
| `Jogatina T1 Segurar` | Tag 1, pressionar e segurar |
| `Jogatina T2 Clique` | Tag 2, pressionar |
| `Jogatina T2 Segurar` | Tag 2, pressionar e segurar |

Como criar um dispositivo virtual (a disponibilidade muda conforme a região e a versão):
- **App SmartThings:** *Menu → Labs → Virtual device / Dispositivo virtual → Switch*; ou
- **Navegador:** em [my.smartthings.com/advanced](https://my.smartthings.com/advanced), entre com sua conta Samsung → *Devices → Create virtual device → Switch*; ou
- **SmartThings CLI:**

```bash
smartthings virtualdevices:create
```

Escolha *VIRTUAL_SWITCH*.

**2) Configure o botão de cada tag.** No app SmartThings, abra a **SmartTag2 do Time 1 → Botão** (*Button*):
- **Pressionar:** ligar o interruptor `Jogatina T1 Clique`.
- **Pressionar e segurar:** ligar o interruptor `Jogatina T1 Segurar`.

Repita na tag do Time 2 com os interruptores `T2`. Se sua versão do app deixar o botão da tag mandar **"Notificar membros"** direto, pule para o passo 3 usando essa ação e dispense os interruptores.

**3) Crie 4 Rotinas** (*Rotinas → + → Adicionar rotina*), uma por interruptor:
- **Se:** `Jogatina T1 Clique` **ligar**.
- **Então:**
  1. *Notificar membros* com a mensagem exata **`JOGATINA T1 CLIQUE`**;
  2. *Controlar dispositivo* → `Jogatina T1 Clique` **desligar**, para que o próximo clique funcione.

| Rotina (Se este interruptor ligar) | Mensagem da notificação |
|---|---|
| Jogatina T1 Clique | `JOGATINA T1 CLIQUE` |
| Jogatina T1 Segurar | `JOGATINA T1 SEGURAR` |
| Jogatina T2 Clique | `JOGATINA T2 CLIQUE` |
| Jogatina T2 Segurar | `JOGATINA T2 SEGURAR` |

O app não diferencia maiúsculas e também aceita `CLICK`/`HOLD` e `TAG1`/`TAG2`. A mensagem pode ter outro texto em volta.

**4) No Jogatina:**
1. Abra *Configurações → Configurar SmartThings*.
2. Escolha **"Notificações das Rotinas"**.
3. Toque em **"Abrir configurações de acesso a notificações"** e ative o **Jogatina**.
4. Confira se as notificações do app SmartThings estão ativadas no celular.

**5) Teste.** Inicie uma partida e clique na Tag 1: o Time 1 deve ganhar um ponto em poucos segundos. Segurar a Tag 1 desfaz o último ponto do Time 1. A **Tag 1 controla sempre o Time 1**, qualquer que seja o nome ou o lado na tela.

> Dica para testar sem as tags: em *Configurações → Configurar SmartThings*, ligue **"Aceitar mensagens de qualquer app"** e mande para você mesmo uma notificação (de um app de mensagens, por exemplo) com o texto `JOGATINA T2 CLIQUE`. Desligue depois do teste.

### Alternativa: API REST com token

1. Gere um token em [account.smartthings.com/tokens](https://account.smartthings.com/tokens) com os escopos de dispositivos (listar, ver status e executar comandos).
2. No Jogatina, em *Configurar SmartThings*, escolha **"API REST com token"**.
3. Cole o token, toque em **Salvar token** e depois em **Listar dispositivos**.
4. Para cada ação, toque em *T1 clique*, *T1 segurar*, *T2 clique* ou *T2 segurar* no dispositivo correspondente:
   - **Interruptores virtuais** (os do passo 1): o app detecta quando o interruptor liga e o desliga em seguida. As tags só precisam do passo 2; as Rotinas do passo 3 não são necessárias.
   - **A própria tag** (se ela mostrar `tag.tagButton`): use o mesmo dispositivo em "clique" e "segurar". O app lê o valor `pushed`/`held` e o horário do evento.
5. A consulta roda só durante a partida, a cada 1,5 s por padrão.

**Limitações:**
- O token pessoal **vale 24 horas**.
- Consultar a cada 1,5 s gasta mais bateria e dados, e dois cliques muito rápidos no mesmo interruptor podem virar um só.

Por isso o modo **Notificações** é o recomendado.

### Se a integração não funcionar

- Tudo continua funcionando pelos botões na tela e pelos botões **+1/Desfazer da notificação**, inclusive com a tela bloqueada, direto da tela de bloqueio.
- O **modo debug** reproduz exatamente o mapeamento das tags.
- **Alternativa de hardware:** um controle Bluetooth de mídia ou de selfie (HID) poderia ser lido diretamente pelo app, sem nuvem e sem atraso. Isso ainda não está implementado, mas a camada `InputSource` está pronta para receber essa fonte.

## Como testar

**Testes automatizados:**

```bash
./gradlew test
```

- `domain` (Kotlin puro):
  - pickleball: 21-19 fecha, 21-20 não fecha, 23-21 fecha, alvos de 11/15/21, melhor de 1/3/5, troca de lado;
  - beach tennis: deuce com vantagem, ponto de ouro, tie-break, 6-4, 7-5, 7-6, fim de partida;
  - desfazer: ilimitado, por time e depois do fim da partida;
  - som: o evento "set concluído" dispara exatamente uma vez por set concluído (desfazer não dispara; refazer dispara de novo), e o som discreto toca a cada ponto, nunca ao desfazer;
  - textos falados e mapeamento/parser das tags.
- `app`:
  - persistência das regras e dos pontos;
  - inversão de lados;
  - detector de acionamentos da API do SmartThings;
  - testes de tela com Robolectric. Eles geram PNGs em `app/build/screenshots/` e clicam nos botões de simulação, de inverter e de mudo.

Em redes com limite de taxa no Maven Central, use um espelho para o Robolectric com `-ProbolectricRepoUrl=<url-do-espelho>`.

**Teste manual no celular:**
1. Ligue o **modo debug** em Configurações e use os botões "Tag 1 clique", "Tag 1 segurar" etc. no placar.
2. Teste com a **tela bloqueada**: com a partida em andamento, bloqueie o celular, use os botões **+1** da notificação e confira o som e a fala.
3. Feche o app pela lista de recentes e abra de novo: o placar deve continuar igual.
