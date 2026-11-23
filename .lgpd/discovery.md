# Discovery técnico — MeuGasto

**Data:** 2026-11-24
**Base:** branch `lgpd/auditoria-skill` a partir de `dev` (`466b792`)
**Método:** leitura estática de código, manifesto, migrations e documentação. Sem acesso à instância Supabase, sem dados reais, sem teste dinâmico.
**Confiança:** cada afirmação abaixo é `Confirmado` (verificado no arquivo citado) ou `Validação externa` (fora do repositório).

## 1. Modelos de dados e migrations

Armazenamento local: Room, banco `meugasto.db`, versão 7 (`data/local/database/AppDatabase.kt:10-27`).

| Entidade | Campos pessoais ou sensíveis | Evidência |
| --- | --- | --- |
| `SupermarketEntity` | nome, CNPJ, cidade, estado | `Entities.kt:9-24` |
| `PurchaseEntity` | data, total, `accessKey`, `accessKeyHash`, `pendingCloudUserId`, `remoteId` | `Entities.kt:26-56` |
| `ItemEntity` | nome, código, quantidade, preço | `Entities.kt:58-84` |
| `DraftEntity` | `content` (payload bruto da nota), `itemsJson` | `Entities.kt:86-95` |
| `ShoppingListEntity` / `ShoppingListItemEntity` | `userId`, nome, estimativas | `Entities.kt:97-127` |

Nuvem: Supabase/PostgreSQL com RLS por `auth.uid()` (`docs/security/supabase-remote-security-follow-up.md`, `supabase/migrations/20260810120000_security_privilege_reconciliation.sql`). Tabelas analíticas agregadas em `supabase/migrations/20261108170000_explicit_item_price_basis.sql:355-480`.

**Confirmado:** `purchases.accessKey` guarda a chave NFC-e de 44 dígitos em texto puro enquanto a compra está pendente de upload (`Repositories.kt:140`, `pendingCloudUser != null`). `setRemoteId` zera a chave na reconciliação (`Daos.kt:111`).

## 2. Rotas, controllers e jobs

- Cliente HTTP: Ktor/OkHttp (`mobile/app/build.gradle.kts:134-138`). Endpoints Supabase em `data/remote/supabase/SupabaseApi.kt`: signup, token, `PUT /auth/v1/user`, RPC `create_purchase_with_items`, inserts REST.
- Sem servidor próprio: o app fala direto com Supabase e com portais SEFAZ via scraping (`domain/nfce/`).
- Job de agregação analítica roda no banco, não no app: `run_analytics_aggregation` sobre compras da nuvem. **Confirmado:** nenhuma referência a `analytics` no código Kotlin (`grep -rln analytics mobile/app/src/main` vazio).
- Atualização de APK: `update/InAppUpdateManager.kt` consulta `https://api.github.com/repos/bashln/MeuGasto/releases/latest` e instala via FileProvider.

## 3. Dependências, SDKs e variáveis

`mobile/app/build.gradle.kts`:

- Compose, Room, Ktor, CameraX, ML Kit, `androidx.security.crypto`.
- **Nenhum SDK de anúncios, analytics de terceiros, crash reporting ou perfilamento.** Confirmado por `grep -i "sentry|firebase|amplitude|mixpanel|facebook"` nos manifests de dependência.
- Credenciais: `SUPABASE_URL`, `SUPABASE_ANON_KEY` via ambiente/`.env` e `BuildConfig` (`build.gradle.kts:37-43`). Chave anônima é pública por design; `service_role` proibido por guardrail (`scripts/privacy-check.sh`).
- `mobile/app.json` existe mas o build Android nativo não usa Expo.

## 4. Permissões Android

`mobile/app/src/main/AndroidManifest.xml`:

- `CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`.
- `RECORD_AUDIO` explicitamente bloqueada com `tools:node="remove"`.
- `allowBackup="false"`.
- `REQUEST_INSTALL_PACKAGES` existe só para auto-atualização do APK; é a permissão mais sensível do conjunto.

## 5. Cookies, trackers e logs

- Não há WebView, pixel ou tracker no cliente.
- **Confirmado:** nenhum `Log.*` com dados de compra ou PII (varredura por `Log.d/e/i/w` em `mobile/app/src/main`).
- Exceção: mensagens de erro de sync exibidas ao usuário podem conter `error.message` de origem de rede (`MainActivity.kt:104`, `SettingsScreen.kt`), sem PII conhecida.
- Auditoria de acesso no banco: `sensitive_access_audit` (migration de hardening), escrita restrita ao servidor.

## 6. Autenticação, consentimento e exclusão

- `SupabaseAuthRepository`: signup, login, refresh, troca de senha e `signOut` (`SupabaseAuthRepository.kt:42-140`).
- **Não existe exclusão de conta no trunk** (implementada no PR #14).
- **Não existe exportação de dados no trunk** (PR #15).
- **Não existe registro de consentimento** de qualquer natureza. Analytics roda sem aviso nem opt-out.
- E-mail do usuário: somente leitura na UI (`SettingsScreen.kt:217`). Nome: salvo só localmente (`ProfileScreen.kt:48`, `UserPreferences.saveUserName`).
- PII em claro no trunk: `user_email`, `user_name`, `user_id` em `SharedPreferences("meugasto_settings")` (`UserPreferences.kt:124-145`). Tokens já estão no cofre (`EncryptedSharedPreferences`, `UserPreferences.kt:43-69`).

## 7. Infraestrutura, regiões e backups

- Sem IaC no repositório; projeto Supabase configurado fora do código. **Validação externa:** região real do projeto (D5), política de backup do plano Supabase, retenção de logs do provedor.
- `allowBackup="false"` no trunk; `dataExtractionRules` entra no PR #18.

## 8. Textos públicos versionados

- `SECURITY.md` (política de segurança, versão 2.0.0) descreve modos local/nuvem, criptografia de tokens e limites do E2EE proposto.
- **Não existe política de privacidade** (arquivo, tela ou URL) no trunk. O texto ao usuário é um parágrafo em `SettingsScreen.kt:330-338` e o onboarding.
- **Não há identificação de controlador, encarregado, canal de direitos ou prazos de retenção** em nenhum texto público.

## 9. Terceiros observados

| Terceiro | Papel provável | Dados | Evidência |
| --- | --- | --- | --- |
| Supabase (Auth + Postgres + RLS) | operador | conta, compras, itens, listas, e-mail | `SupabaseApi.kt`, migrations |
| GitHub (Releases API) | operador de distribuição | IP, versão do app na consulta | `InAppUpdateManager.kt` |
| Portais SEFAZ estaduais | controladores independentes (fonte pública) | URL/chave da nota consultada | `domain/nfce/strategies/` |
| Google Play (distribuição) | operador da loja (se publicado por lá) | instalação, dispositivo | fora do repositório |

## 10. O que este discovery não prova

- Não prova ausência de vazamento em produção nem configuração real de RLS na instância viva.
- Não substitui RIPD, ROPA nem parecer jurídico.
- Não cobre o comportamento de builds antigas já instaladas (v0.5.8 e anteriores).
