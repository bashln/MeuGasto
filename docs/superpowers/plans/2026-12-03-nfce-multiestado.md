# NFC-e multiestado — plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ler NFC-e de RS, RJ, ES, PE, SC e SP no aparelho, com GET-first e fallback WebView, sem enviar dados a servidor.

**Architecture:** Catálogo de portais por UF (cUF manda), fetcher HTTP com detecção de bloqueio, parsers por família de layout (Jsoup), e tela WebView que devolve HTML para o mesmo parser. Desconto e forma de pagamento só em memória.

**Tech Stack:** Kotlin, Ktor client (existente), Jsoup 1.18.3, Compose + AndroidView WebView, JUnit4 + Ktor MockEngine.

**Spec:** `docs/superpowers/specs/2026-12-03-nfce-multiestado-design.md`

## Global Constraints

- Nenhum dado da nota sai do aparelho; nenhum servidor novo.
- Não ler CPF nem nome do consumidor.
- Allowlist de host exata por UF; WebView não navega fora dela.
- Fixtures sem CPF (o `repo-hygiene-check` barra) e sem chave real.
- `NfceScrapedData` pode crescer; `Purchase`/Room/Supabase não mudam.
- Gate antes de declarar pronto: `make guardrails` e `bin/trust-check`; CI roda `./gradlew test`.
- Local sem SDK era bloqueio; SDK 35 instalado em `/home/agente/android-sdk` e `mobile/local.properties` (gitignored).

## Review Focus

- QR com `p=` cru (pipes) e percent-encoded deve dar a mesma chave.
- Portal que responde 200 com "Request Rejected" não pode virar `ParseFailure`.
- Redirect RS `www.sefaz.rs.gov.br` → `dfe-portal.svrs.rs.gov.br` não pode ser bloqueado.
- Host válido de outra UF não pode ser aceito para a UF da chave.
- Item com quantidade decimal (`0,750`) e milhar (`1.234,56`) não pode trocar preço por quantidade.

---

### Task 1: QR + catálogo

**Files:**
- Create: `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/NfceQrCode.kt`
- Create: `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/NfcePortalCatalog.kt`
- Test: `mobile/app/src/test/kotlin/com/prati/meugasto/domain/nfce/NfceQrCodeTest.kt`
- Test: `mobile/app/src/test/kotlin/com/prati/meugasto/domain/nfce/NfcePortalCatalogTest.kt`

**Interfaces:**
- Produces:
  - `data class NfceQrCode(val accessKey: String, val uf: String, val rawUrl: String, val version: Int?)`
  - `object NfceQrCodeParser { fun parse(url: String): NfceQrCode }` (lança `NfceScrapeException.InvalidUrl`)
  - `enum class NfceLayout { TAB_RESULT, SVRS_ITEM }`
  - `enum class NfceFetchMode { HTTP_GET, WEBVIEW }`
  - `data class NfcePortalSpec(val uf: String, val cuf: String, val hosts: List<String>, val redirectHosts: List<String>, val layout: NfceLayout, val fetchMode: NfceFetchMode, val validated: Boolean)`
  - `object NfcePortalCatalog { fun byUf(uf: String): NfcePortalSpec?; fun supports(uf: String): Boolean; fun supportedUfs(): List<String>; fun accepts(spec: NfcePortalSpec, url: String): Boolean }`

- [ ] **Step 1: Write failing tests** — chave válida de 44 dígitos com `p=` cru, com `%7C`, e com `chNFe=`; rejeitar ambiente 2; rejeitar host fora da UF; aceitar redirect do RS.
- [ ] **Step 2: Run** `cd mobile && ./gradlew test --tests "*NfceQrCodeTest" --tests "*NfcePortalCatalogTest"` — esperar falha de compilação.
- [ ] **Step 3: Implementar** as duas classes com a tabela de UFs da spec.
- [ ] **Step 4: Rodar** os mesmos testes — PASS.
- [ ] **Step 5: Commit** `feat(nfce): add qr parser and portal catalog`.

### Task 2: Detector de bloqueio

**Files:**
- Create: `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/NfceBlockDetector.kt`
- Test: `mobile/app/src/test/kotlin/com/prati/meugasto/domain/nfce/NfceBlockDetectorTest.kt`

**Interfaces:**
- Produces: `enum class BlockReason { Waf, JavaScriptRequired, Captcha, ParseMismatch }`; `object NfceBlockDetector { fun detect(status: Int, body: String): BlockReason? }`

- [ ] **Step 1: Teste falhando** — 200 + "Request Rejected" → `Waf`; "Please enable JavaScript" → `JavaScriptRequired`; "captcha" → `Captcha`.
- [ ] **Step 2: Rodar** — falha.
- [ ] **Step 3: Implementar** marcadores case-insensitive.
- [ ] **Step 4: Rodar** — PASS.
- [ ] **Step 5: Commit** `feat(nfce): detect portal blocks`.

### Task 3: Parsers por layout

**Files:**
- Modify: `mobile/gradle/libs.versions.toml`, `mobile/app/build.gradle.kts` (Jsoup 1.18.3)
- Create: `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/parser/NfceHtmlParser.kt`
- Create: `.../parser/TabResultParser.kt`
- Create: `.../parser/SvrsItemParser.kt`
- Create fixtures: `mobile/app/src/test/resources/nfce/es-tabresult.html`, `rs-svrs.html`, `pe-tabresult.html`
- Test: `mobile/app/src/test/kotlin/com/prati/meugasto/domain/nfce/NfceHtmlParserTest.kt`

**Interfaces:**
- Consumes: `NfceQrCode`, layouts.
- Produces: `interface NfceHtmlParser { fun parse(html: String, qr: NfceQrCode): NfceScrapedData }`; `object NfceHtmlParsers { fun forLayout(layout: NfceLayout): NfceHtmlParser }`.

- [ ] **Step 1: Fixtures** — ES real sanitizada (origem `ypereirars/nfcescrapper`, MIT), RS e PE sintéticas com o template real.
- [ ] **Step 2: Teste falhando** — ES: 37 itens, total 258.54, itemsTotal 262.52, desconto 3.98, forma "Dinheiro"; RS: item e total; PE: item.
- [ ] **Step 3: Rodar** — falha.
- [ ] **Step 4: Implementar** parsers Jsoup.
- [ ] **Step 5: Rodar** — PASS.
- [ ] **Step 6: Commit** `feat(nfce): parse tabResult and SVRS layouts`.

### Task 4: Modelo e pipeline

**Files:**
- Modify: `NfceModels.kt` (+ `itemsTotal`, `declaredDiscount`, `paymentMethod`)
- Modify: `NfcePayloadValidator.kt` (não zerar desconto; manter total autoritativo)
- Create: `NfceImportService.kt`
- Delete: `NfceStateStrategy.kt`, `strategies/RsNfceStrategy.kt`, `strategies/RjNfceStrategy.kt`, `NfceScraperEngine.kt` (ou reduzir a fetch)
- Modify: `NfceStateRegistry.kt` (só utilidades de UF) ou remover
- Test: `NfceImportServiceTest.kt` (MockEngine 200/403/desafio/redirect)

**Interfaces:**
- Produces: `class NfceImportService(fetcher: NfceFetcher = HttpNfceFetcher())` com `suspend fun import(url: String): NfceImportOutcome`, `fun importHtml(html: String, url: String): Result<NfceScrapedData>`; `sealed interface NfceImportOutcome { Imported, NeedsHumanVerification(url, reason), Failed(error) }`; `interface NfceScraper { suspend fun scrapeUrl(url: String): Result<NfceScrapedData> }` mantido para o ViewModel.

- [ ] **Step 1: Testes falhando** — 200 HTML → `Imported`; 200 "Request Rejected" → `NeedsHumanVerification(Waf)`; redirect fora da allowlist → `Failed`; UF sem catálogo → `Failed(UnsupportedState)`.
- [ ] **Step 2: Rodar** — falha.
- [ ] **Step 3: Implementar** fetch + parse; remover estratégias antigas e migrar testes RJ/RS.
- [ ] **Step 4: Rodar** suíte inteira — PASS.
- [ ] **Step 5: Commit** `refactor(nfce): replace per-state strategies with import service`.

### Task 5: WebView on-device

**Files:**
- Create: `mobile/app/src/main/kotlin/com/prati/meugasto/ui/screens/scanner/HumanVerificationScreen.kt`
- Modify: `ScanQrCodeScreen.kt` (novo estado), `ScanViewModel.kt` (chamada e retorno)
- Test: `ScanViewModelTest.kt` (estado NeedsHuman + retorno de HTML)

- [ ] **Step 1: Teste falhando** — ViewModel: resultado `NeedsHumanVerification` vira `ScanState.HumanVerification`; `onHumanVerificationDone(html)` vira `Confirmation`.
- [ ] **Step 2: Rodar** — falha.
- [ ] **Step 3: Implementar** tela e estado; WebView com allowlist, botão "Concluir leitura", cancelar.
- [ ] **Step 4: Rodar** — PASS.
- [ ] **Step 5: Commit** `feat(nfce): add on-device webview fallback`.

### Task 6: Confirmação, docs e gate

**Files:**
- Modify: `ConfirmationScreen` (linha de desconto quando `declaredDiscount > 0`)
- Modify: `docs/product/nfce-implementation-backlog.md`
- Create: `docs/development/nfce-adding-a-state.md` (como adicionar UF e fixture sem PII)
- Modify: `AGENTS.md` (só o que foi validado com nota real: RS)

- [ ] **Step 1: Implementar** linha de desconto e docs.
- [ ] **Step 2: Rodar** `make guardrails`, `bin/trust-check`, `make test`; colar saída.
- [ ] **Step 3: Commit** `docs(nfce): document state coverage and fixture workflow`.
- [ ] **Step 4: Push** branch `feat/nfce-multistate`, abrir PR com `## Why/What changed/Scope/Tradeoffs/Blast Radius/Verification`.
