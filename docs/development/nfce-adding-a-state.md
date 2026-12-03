# Adicionar uma UF à leitura de NFC-e

Passo a passo para incluir um estado novo sem chute.

## 1. Descobrir o portal e a URL do QR

1. Consiga uma nota real da UF (QR impresso ou link do QR).
2. Registre host e caminho da URL, por exemplo
   `https://www.nfce.fazenda.sp.gov.br/qrcode?p=<chave>|2|1|1|<hash>`.
3. Teste o GET sem browser:

   ```sh
   curl -s -o /tmp/nota.html -w "%{http_code}\n" -A "Mozilla/5.0" "<url-do-qr>"
   ```

   - 200 com `#tabResult` ou `tr[id^=Item]`: caminho HTTP serve.
   - 200/403 com "Request Rejected", "captcha", "enable JavaScript": use WebView.
   - timeout ou erro de TLS: WebView também.

## 2. Escolher o layout

| Sinal no HTML | Família |
| --- | --- |
| `#tabResult` com `.txtTit`, `.Rqtd`, `.RUN`, `.valor` | `TAB_RESULT` |
| `tr[id^=Item]` com as mesmas classes, sem `#tabResult` | `SVRS_ITEM` |

Layout novo = parser novo em
`mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/parser/`,
mais um valor no enum `NfceLayout` e um teste com fixture.

## 3. Registrar no catálogo

Edite `NfcePortalCatalog.specs`:

```kotlin
NfcePortalSpec(
    uf = "XX",
    cuf = "00",
    hosts = listOf("portal.sefaz.xx.gov.br"),
    redirectHosts = listOf(), // só se o portal redirecionar para outro host
    layout = NfceLayout.TAB_RESULT,
    fetchMode = NfceFetchMode.HTTP_GET,
    validated = false
)
```

`fetchMode = WEBVIEW` quando o GET não entrega o DANFE.

## 4. Capturar a fixture sem PII

1. Salve o HTML em `mobile/app/src/test/resources/nfce/<uf>-<layout>.html`.
2. Remova nome do consumidor, CPF, endereço e qualquer chave real.
3. Troque o nome do mercado e o CNPJ por valores fictícios.
4. Rode o gate de higiene; ele barra CPF no formato `000.000.000-00`:

   ```sh
   make guardrails
   ```

## 5. Provar

1. Teste de parser novo com a fixture, valores esperados copiados da nota.
2. `./gradlew test` verde.
3. Leia uma nota real no aparelho e só então marque a UF em `AGENTS.md`.

## 6. Quando o portal muda

Sintoma: `NeedsHumanVerification` com `ParseMismatch`, ou itens faltando.
Recapture a fixture, ajuste o parser e rode os testes. Não relaxe a validação
para "aceitar qualquer coisa".
