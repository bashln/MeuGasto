# Design: leitura NFC-e multiestado no aparelho

Data: 2026-12-03
Status: aprovado (abordagem C)
Related: `docs/product/nfce-implementation-backlog.md`

## Intenção

Hoje o MeuGasto lê NFC-e de RS e RJ com um GET e um parser por UF. O objetivo é
ler notas de todo o Brasil sem digitar nada, mantendo a promessa de privacidade:
nenhum dado da nota sai do aparelho.

O caminho aprovado é **GET-first + WebView on-device**. O que já responde HTML é
lido por HTTP; o que bloqueia é carregado no próprio portal dentro de um WebView
e extraído por JavaScript. Se o portal pedir captcha, o usuário resolve na tela.

## Evidência que sustenta o desenho

Medições feitas em 2026-12-03, um GET por portal, UA de Chrome Android:

| UF | Resultado |
| --- | --- |
| PE | 200 com HTML do portal (consulta respondeu "nota não encontrada") |
| RS | 302 → portal (já suportado) |
| MG, MS | 200, porém página com captcha |
| SP | 403 de WAF ("Request Rejected" + support ID) |
| PR | 200 com "Please enable JavaScript" |
| ES | timeout de conexão no teste |
| BA, GO, CE, MA, RN | endpoint de QR testado não respondeu |

Fonte de layout: extensão Chrome MIT `roremeol/nfce_to_csv` prova que SP, RJ, ES,
SC e PE compartilham o mesmo template `#tabResult` (`.txtTit`, `.RCod`,
`.Rqtd`, `.RUN`, `.RvlUnit`, `.valor`). RS usa `tr[id^=Item]` com as mesmas
classes; MA usa tabela `tr[id^=Item]` por colunas.

Sobre o Méliuz: a organização pública no GitHub não tem repositório de NFC-e. O
app é fechado e aceita chave de acesso além de QR, o que implica consulta por
chave com captcha resolvido no backend deles. Nada do código deles é reutilizável;
o valor está no catálogo de campanhas, não no scraper.

## Objetivos

- Uma única pipeline de importação que serve para todas as UFs conhecidas.
- Parser declarativo por família de layout, não uma classe por estado.
- Fallback WebView quando o portal bloqueia HTTP ou exige JS/captcha.
- Extrair total, desconto declarado, forma de pagamento e itens.
- Testes de contrato com fixtures HTML reais (sem PII).
- Nenhuma chamada a servidor nosso; nenhum dado da nota sai do aparelho.

## Não-objetivos (fase 1)

- Consulta por chave digitada (só QR). Requer captcha e fica para fase 3.
- Backend, browser headless, serviço de captcha.
- OCR de foto da nota.
- Persistir desconto em banco (não há coluna; `totalPrice` segue autoritativo).
- Marcar em `AGENTS.md` UFs sem validação com nota real.

## Anti-objetivos

- Enviar HTML, chave ou CPF da nota para qualquer servidor.
- Extrair CPF ou nome do consumidor — esses campos nem são lidos.
- Burlar captcha de forma automatizada.
- Baixar/analisar APK de terceiros.

## Restrições

- AGPLv3; dependências precisam ser compatíveis.
- Android sem SDK local nesta VPS: compilação e testes rodam no CI.
- Gate local sem SDK: `make guardrails` (privacidade, higiene, segredos).
- Allowlist de host por UF; WebView não pode navegar fora dela.
- Fixtures não podem conter CPF (o `repo-hygiene-check` barra).

## Abordagens consideradas

**A. Só GET + parser por UF.** Menor mudança, mas SP/PR/MG/MS ficam fora e cada
UF vira código novo. Rejeitada: teto de cobertura baixo.

**B. Backend scraper.** Cobre tudo, mas manda dados da nota para um servidor e
exige infra e resolução de captcha. Rejeitada: contraria o princípio do projeto.

**C. GET-first + WebView on-device (escolhida).** Mantém o caminho rápido onde o
portal responde, usa o motor do sistema quando há WAF/JS/captcha, e mantém o dado
no aparelho. Custo: uma tela nova e extração via JS.

## Desenho

### 1. Identidade da nota

`NfceQrCode` (novo, `domain/nfce`): `accessKey` (44 dígitos), `uf` (derivada do
cUF), `rawUrl`, `version`. Parser aceita `p=` com pipes crus e URL-encoded,
valida tamanho e dígitos, rejeita ambiente de homologação (`ambiente=2`).

A chave continua sendo a identidade usada na deduplicação de compra.

### 2. Catálogo de portais

Substitui `NfceStateStrategy` + estratégias por estado.

```kotlin
enum class NfceLayout { TAB_RESULT, SVRS_ITEM, MA_ITEM_TABLE, GENERIC }
enum class NfceFetchMode { HTTP_GET, WEBVIEW }

data class NfcePortalSpec(
    val uf: String,
    val cuf: String,
    val hosts: List<String>,      // host exato, sem wildcard amplo
    val layout: NfceLayout,
    val fetchMode: NfceFetchMode,
)
```

`NfcePortalCatalog` guarda a lista e resolve por UF e por URL. `HTTP_GET` só para
portais medidos como acessíveis via GET (RS, PE). SP, PR, ES, MG, MS e demais
entram como `WEBVIEW`.

Resolução é **por cUF da chave**, não pelo host. O host só valida pertencimento:
se o host da URL não estiver na lista da UF, rejeita. Isso evita que a mesma nota
seja interpretada com layout errado e impede redirect cross-UF.

Fase 1 registra:

| UF | Hosts (exatos) | Layout | Fetch | Fixture |
| --- | --- | --- | --- | --- |
| RS | `dfe-portal.svrs.rs.gov.br`, `www.sefaz.rs.gov.br`, `sefaz.rs.gov.br` | SVRS_ITEM | HTTP_GET | sintética + nota real do usuário |
| RJ | `consultadfe.fazenda.rj.gov.br`, `nfce.fazenda.rj.gov.br` | TAB_RESULT | HTTP_GET | sintética |
| ES | `app.sefaz.es.gov.br` | TAB_RESULT | WEBVIEW | real sanitizada (MIT, `ypereirars/nfcescrapper`) |
| PE | `nfce.sefaz.pe.gov.br` | TAB_RESULT | HTTP_GET | sintética |
| SC | `sat.sef.sc.gov.br` | TAB_RESULT | WEBVIEW | sintética |
| SP | `www.nfce.fazenda.sp.gov.br` | TAB_RESULT | WEBVIEW | sintética |

`redirectHosts` por spec: RS inclui `dfe-portal.svrs.rs.gov.br`; SC inclui
`sat.sef.sc.gov.br`. Sem isso o redirect legítimo é bloqueado.

PR sai da fase 1: layout desconhecido e portal exige JS. MA sai: endpoint não
respondeu e não há fixture para validar ordem de colunas.

UF conhecida sem spec retorna `UnsupportedState` com a lista de UFs registradas.

### 3. Parsers por família

`NfceHtmlParser` (interface) + implementações:

- `TabResultParser`: `#tabResult tr`, seletores do template comum. Serve SP, RJ,
  ES, SC, PE.
- `SvrsItemParser`: `tr[id^=Item]` com `.txtTit/.Rqtd/.RUN/.valor` e
  `#linhaTotal`. Serve RS.
- `MaItemTableParser`: `tr[id^=Item]` por colunas. Serve MA.
- `GenericParser`: última tentativa para UF sem layout conhecido. Só aceita o
  resultado se a soma dos itens bater com o total declarado dentro de tolerância
  (1%) e houver ao menos um item. Sem isso, falha explícita.

Parsing com Jsoup (MIT, sem dependências transitivas). Regex atual sai.

Seletores exatos do template comum (`#tabResult`), confirmados na fixture real:

- nome: `.txtTit` (primeiro)
- código: `.RCod` → dígitos
- quantidade: `.Rqtd` → número após "Qtde.:"
- unidade: `.RUN` → texto após "UN:"
- preço unitário: `.RvlUnit`
- total da linha: `.valor`
- total de itens: `label` "Qtd. total de itens" + `.totalNumb`
- valor total: "Valor total R$"
- desconto: "Descontos R$"
- valor a pagar: "Valor a pagar R$"
- forma de pagamento: `#linhaForma` / "Forma de pagamento"
- emissão: "Emissão"

Campos extraídos: estabelecimento, CNPJ, cidade/UF, itens (nome, código, qtd,
unidade, preço), total de itens, desconto declarado, valor a pagar, forma de
pagamento, data de emissão. CPF/nome do consumidor não são lidos.

`NfceScrapedData` ganha `itemsTotal`, `declaredDiscount` e `paymentMethod`, todos
opcionais. Desconto é exibido na confirmação; **não** entra em `Purchase` nem em
Room/Supabase — sem migration. `totalPrice` segue sendo o valor a pagar.

### 4. Pipeline

O motor já existente (`NfceScraperEngine`) absorve a pipeline: `scrapeUrl`
devolve `Result<NfceScrapedData>` e, quando o portal exige verificação, falha com
`NfceScrapeException.VerificationRequired(url, stateUf, allowedHosts)`. O ViewModel
usa esse erro para abrir o WebView e depois chama `parseHtml(html, finalUrl)`.

Passos:
1. valida URL e resolve spec (host, https, sem userinfo);
2. `WEBVIEW` → `NeedsHumanVerification` direto;
3. `HTTP_GET` → fetch com redirects limitados e tamanho máximo (lógica atual);
4. detecta bloqueio por status (403/429/503) e por marcadores de corpo
   (`Request Rejected`, `enable JavaScript`, `Just a moment`, `cf-chl`,
   `captcha`) → `NeedsHumanVerification`;
5. parseia pelo layout do spec; falha de parse em HTTP vira
   `NeedsHumanVerification` (o HTML pode ter sido o desafio, não o DANFE).

Detecção de bloqueio ignora o status quando o corpo é desafio: SP devolve **200**
com "Request Rejected". Por isso os marcadores de corpo são obrigatórios, não
apenas 403/429/503.

A detecção usa `NfceChallengeDetector` (Cloudflare/TSPD/recaptcha) e a política de
navegação usa `NfceWebViewPolicy`, ambos já em dev.

### 5. WebView

`NfceVerificationDialog` (Compose + `AndroidView`, já existente em dev):
- carrega a URL com JS e DOM storage; sem acesso a arquivo; sem mixed content;
- `shouldOverrideUrlLoading` só permite hosts do spec; fora disso, bloqueia;
- botão "Concluir leitura" habilita em `onPageFinished`;
- extração: JS devolve `outerHTML` do documento e de iframes same-origin;
- "Cancelar" volta para o scanner.

O HTML capturado entra no mesmo pipeline de parse do GET. Um caminho de parsing,
dois caminhos de fetch.

### 6. UI/estado

`ScanState.HumanVerification(url, stateUf, allowedHosts)` já existe em dev.
`ScanViewModel`: `onQrDetected` → motor; `VerificationRequired` → estado;
`onVerificationHtmlCaptured(html, currentUrl)` → parse e segue para `Confirmation`.

### 7. Erros

Mantém a taxonomia atual (`InvalidUrl`, `UnsupportedState`, `NetworkFailure`,
`ParseFailure`) e adiciona `Blocked(reason)`. Mensagem de UF não suportada passa a
listar as UFs registradas no catálogo.

## Testes

- `NfceQrCodeTest`: chave válida/inválida, pipes crus e encoded, ambiente,
  cUF → UF.
- `NfcePortalCatalogTest`: match exato de host, rejeição de http/userinfo,
  UF sem spec.
- `NfceBlockDetectorTest`: status e marcadores.
- `NfceHtmlParserTest`: uma fixture por família; golden data.
- `NfceImportServiceTest`: Ktor MockEngine para 200, 403, HTML de desafio,
  redirect fora da allowlist.
- Fixtures em `mobile/app/src/test/resources/nfce/`, sanitizadas (sem CPF,
  sem nome, chave fictícia).
- Testes atuais de RJ/RS reescritos para o novo parser.

Validação real: RS via nota conhecida; PE pelo portal acessível. SP/PR/MG/MS só
após fixture real — até lá a cobertura em `AGENTS.md` não muda.

## Sequência de entrega

1. QR + catálogo + parsers + block detector + service, com testes e fixtures.
2. Remoção das estratégias antigas e migração dos testes.
3. Tela WebView + ViewModel + estado.
4. Doc de operação: como adicionar UF e capturar fixture sem PII.

Cada passo termina com CI verde antes do próximo.

## Decisões resolvidas depois do builder check

- **Hosts:** tabela acima; RS e SC precisam do host de redirect.
- **Conflito cUF × host:** cUF manda; host precisa pertencer à UF.
- **RJ não regride:** continua `HTTP_GET`; WebView só entra quando o GET bloqueia.
- **MA/PR:** fora da fase 1 (sem fixture / layout desconhecido).
- **Desconto:** só em `NfceScrapedData` e na confirmação; sem migration.
- **`GenericParser`:** fica para a fase 2, quando existir UF sem layout conhecido.
  Na fase 1, layout desconhecido falha claro.
- **Retry:** um retry só para erro de rede transitório, sem backoff exponencial.
- **Iframe:** helper `WebViewCapture.collectHtml(webView)` que concatena o
  documento principal e iframes same-origin.

## Decisões deixadas ao construtor

- Nome final das classes de parser e do serviço dentro dos arquivos propostos.
- Texto exato das mensagens de UI para o caso experimental.
