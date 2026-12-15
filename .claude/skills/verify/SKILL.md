---
name: verify
description: Prove MeuGasto still imports NFC-e (RS and RJ) by running real unit fixtures and the live SEFAZ portal contract before shipping or after any change under domain/nfce, AndroidManifest, network security config, or Gradle dependencies.
---

# Verify MeuGasto NFC-e import

Surface: the Android app's scrape/parse core (`NfceScraperEngine` and
`domain/nfce/**`). Runs on the JVM with the real Ktor/OkHttp client, sem
emulador e sem conta Supabase. Não grava no banco nem no servidor.

## 1. Offline regression (rápido, sem rede)

```bash
cd mobile
./gradlew testDebugUnitTest --tests 'com.prati.meugasto.domain.nfce.*'
```

Expected: `BUILD SUCCESSFUL`. Evidence files:
`mobile/app/build/test-results/testDebugUnitTest/TEST-com.prati.meugasto.domain.nfce.*.xml`
(`failures="0" errors="0"` em cada arquivo).

## 2. Contrato vivo (portais SEFAZ de verdade)

RS (URL padrão conhecida, sempre roda):

```bash
bash scripts/nfce-contract.sh
```

RJ (repo não guarda cupom RJ real; use uma URL de QR de nota sua):

```bash
NFCE_CONTRACT_RJ_URL='https://consultadfe.fazenda.rj.gov.br/consultaNFCe/paginas/consultaQRCode.faces?p=33...' \
  bash scripts/nfce-contract.sh
```

O teste `NfceLiveContractTest` chama `NfceScraperEngine().scrapeUrl(...)` e
exige: `accessKey` (RS igual ao QR), `supermarket.state` RS/RJ, nome do
mercado, pelo menos 1 item, total > 0 e data `YYYY-MM-DD`. Sem
`NFCE_LIVE_CONTRACT=1` (ou sem `NFCE_CONTRACT_RJ_URL` para RJ) o teste é
`skipped` pelo Gradle, não passa por engano.

Evidência: `mobile/app/build/test-results/testDebugUnitTest/TEST-com.prati.meugasto.domain.nfce.NfceLiveContractTest.xml`
com `tests="..." failures="0" errors="0"` e `<skipped/>` ausente nos casos
executados.

## 3. Quando rodar

- Todo PR/release que toque `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/**`,
  `AndroidManifest.xml`, `res/xml/network_security_config.xml`, `build.gradle.kts`
  ou dependências Ktor/OkHttp.
- Antes de publicar tag `vX.Y.Z.W`: o workflow `release.yml` roda o contrato
  vivo automaticamente antes de assinar o APK; falha ali bloqueia a release.

## 4. Como ler a falha

- `NetworkFailure`: portal fora, redirector/URL errada, TLS ou `Cleanup`/reset
  de conexão. RS usa SVRS direto com fallback; confira os hosts consultados.
- `ParseFailure`: o HTML do portal mudou de layout; atualize fixture e parser.
- `InvalidUrl`: QR fora do padrão/UF/modelo; não é regressão de importação.
- Nota em contingência (portal responde `234`/`235`): indisponível na SEFAZ,
  não é falha do importador. Teste com uma nota autorizada.

## 5. Isolamento

Pode rodar em paralelo: só leitura HTTP nos portais públicos e diretório
`mobile/app/build/`. Não precisa de segredo, emulador ou aparelho. Para RJ,
use cupom próprio e não versione a URL (é dado fiscal seu); em CI,
configure `NFCE_CONTRACT_RJ_URL` como secret do ambiente.
