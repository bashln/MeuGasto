# Mapa de Dados Pessoais — MeuGasto

**Versão**: v1 | **Status**: Preliminar (bases legais pendentes em L3) | **Data**: 2026-11-24
**Responsável técnico / Canal**: pendente — decisão D2 (canal ATPP obrigatório, Art. 11 da Res. CD/ANPD nº 2/2022)
**Base**: `dev` (`466b792`); evidências em `.lgpd/discovery.md`

## 1. Atividades de Tratamento

### A001 — Cadastro e autenticação de conta

| Campo | Valor |
|---|---|
| Slug | `a001-conta` |
| Finalidade (Art. 6º, I) | Criar e autenticar a conta opcional de nuvem para sincronizar compras |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md#a001--cadastro-e-autenticação-de-conta)) |
| Categorias de titulares | Usuários adultos; acesso por adolescentes é possível (sem aferição de idade) |
| Dados comuns | e-mail, senha (hash no Supabase/GoTrue), `user_id`, tokens de sessão, nome de exibição |
| Dados sensíveis (Art. 5º, II) | Não |
| Origem / Coleta | Formulário no app; sessão retornada pelo Supabase Auth |
| Sistemas internos | `auth.users` (Supabase), `profiles`; tokens no `EncryptedSharedPreferences`; e-mail/nome/`user_id` em `SharedPreferences` em claro no trunk (`UserPreferences.kt:124-145`) |
| Terceiros e Papel Jurídico | Supabase (**Operador**) |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); mecanismo: cláusulas-padrão da Res. CD/ANPD nº 19/2024 (D5 resolvido em 2026-11-24) |
| Retenção | Enquanto a conta existir; exclusão em cascata no PR #14 |
| Controles de segurança | TLS, JWT, RLS por `auth.uid()`, Keystore para tokens |
| Alto risco (Res. 2/2022, Art. 4º)? | Não |
| Owner | projeto (mantenedor único) |

### A002 — Sincronização de compras e itens na nuvem

| Campo | Valor |
|---|---|
| Slug | `a002-sync-compras` |
| Finalidade | Guardar o histórico de compras e permitir uso em mais de um aparelho |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md)) |
| Categorias de titulares | Usuários autenticados |
| Dados comuns | compras (data, total, mercado, CNPJ, cidade, estado), itens (nome, código, quantidade, preço), `user_id`, chave NFC-e durante o upload e hash SHA-256 depois |
| Dados sensíveis (Art. 5º, II) | Não por categoria; itens podem revelar saúde/religião por inferência (ex.: medicamento, produto religioso) — registrar no RIPD |
| Origem / Coleta | Leitura do QR Code da NFC-e no aparelho, enviada ao Supabase |
| Sistemas internos | `purchases`, `items`, `supermarkets`, `profiles` (PostgreSQL/Supabase) |
| Terceiros e Papel Jurídico | Supabase (**Operador**) |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); SCCs da Res. 19/2024 |
| Retenção | Enquanto a conta existir (D4) |
| Controles de segurança | TLS, RLS, `REVOKE` de `anon`, rate limit no banco, `accessKey` zerada na reconciliação (`Daos.kt:111`) |
| Alto risco? | Não pelo teste cumulativo; inferência de saúde a partir de itens exige RIPD preventivo |
| Owner | projeto |

### A003 — Leitura de NFC-e (scanner + portais SEFAZ)

| Campo | Valor |
|---|---|
| Slug | `a003-nfce` |
| Finalidade | Extrair itens e valores da nota fiscal a partir do QR Code |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md)) (execução do serviço pedido pelo titular) |
| Categorias de titulares | Usuários do app; o documento fiscal pode conter CPF do consumidor se informado no ato da compra |
| Dados comuns | URL e chave de acesso (44 dígitos), itens, valores, mercado, CNPJ, data; HTML bruto do portal no fluxo de scraping |
| Dados sensíveis (Art. 5º, II) | Não coletado pelo parser (`NfceModels.kt` não lê CPF); o HTML bruto pode conter CPF do titular quando a nota foi emitida com CPF |
| Origem / Coleta | Fornecido pelo titular (QR Code) + observado em portal público estadual |
| Sistemas internos | Nenhum servidor próprio; processamento no aparelho; `drafts.content` guardaria o payload bruto se rascunhos forem persistidos |
| Terceiros e Papel Jurídico | Portais SEFAZ estaduais (**Controladores Independentes** do sistema fiscal; o app apenas consulta) |
| Transferência internacional | Não |
| Retenção | Chave em texto puro só enquanto o upload está pendente; hash mantido para deduplicação |
| Controles de segurança | Câmera sem gravação; validação de payload (`NfcePayloadValidator.kt`); hash em vez de chave |
| Alto risco? | Não; exposição do portal é pública |
| Owner | projeto |

### A004 — Armazenamento local-first e listas de compras

| Campo | Valor |
|---|---|
| Slug | `a004-local` |
| Finalidade | Funcionar sem conta e sem rede; organizar listas e comparação de preços |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md)) quando há conta; fora do escopo do controlador quando 100% local sem conta |
| Categorias de titulares | Usuários do aparelho |
| Dados comuns | compras, itens, mercados, listas, itens de lista, rascunhos, preferências (tema, modo, onboarding) |
| Dados sensíveis (Art. 5º, II) | Não |
| Origem / Coleta | Digitado pelo titular ou importado da NFC-e |
| Sistemas internos | Room `meugasto.db` v7 (sandbox do app), `SharedPreferences` |
| Terceiros e Papel Jurídico | Nenhum |
| Transferência internacional | Não |
| Retenção | Sem prazo definido (gap D4) |
| Controles de segurança | Sandbox Android, `allowBackup="false"`, `dataExtractionRules` no PR #18, PII no cofre no PR #16 |
| Alto risco? | Não |
| Owner | projeto |

### A005 — Analytics agregado de preços

| Campo | Valor |
|---|---|
| Slug | `a005-analytics` |
| Finalidade | Inteligência coletiva de preços por item, mercado, cidade e data |
| Base legal | Art. 7º, I — consentimento opt-in; alternativa Art. 7º, IX com LIA e RIPD ([legal-basis.md](./legal-basis.md#a005--analytics-agregado-de-preços)) |
| Categorias de titulares | Usuários de nuvem; agregado sem identificação direta |
| Dados comuns | preço por item, mercado, cidade, estado, data; `COUNT(DISTINCT p.user_id)` usado só na agregação |
| Dados sensíveis (Art. 5º, II) | Não nas tabelas finais; derivável de itens específicos |
| Origem / Coleta | Inferido de compras sincronizadas (finalidade secundária) |
| Sistemas internos | `analytics_item_prices`, `analytics_market_baskets`, `analytics_price_trends` (k=5 hoje) |
| Terceiros e Papel Jurídico | Supabase (**Operador**) |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); SCCs da Res. 19/2024 |
| Retenção | Indefinida hoje; proposta 24 meses (D4) |
| Controles de segurança | Sem `user_id` nas tabelas; `REVOKE` de leitura por cliente; acesso só por role agregadora; k=5 (D6 propõe 10) |
| Alto risco? | **RIPD preventivo recomendado**: finalidade secundária, risco de reidentificação em buckets pequenos e inferência de saúde a partir de itens. Não preenche hoje o teste cumulativo por escala, mas exige governança. |
| Owner | projeto |

### A006 — Atualização in-app do APK

| Campo | Valor |
|---|---|
| Slug | `a006-update` |
| Finalidade | Verificar e instalar novas versões do app |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md)) / legítimo interesse em segurança |
| Categorias de titulares | Usuários do app |
| Dados comuns | IP e user-agent na chamada à API do GitHub; versão instalada; APK assinado baixado |
| Dados sensíveis (Art. 5º, II) | Não |
| Origem / Coleta | Observado na requisição HTTPS |
| Sistemas internos | Nenhum; cache temporário em `cache/updates/` |
| Terceiros e Papel Jurídico | GitHub (**Operador** de distribuição) |
| Transferência internacional | Sim — GitHub (EUA), mecanismo a definir (SCCs da Res. 19/2024) |
| Retenção | APK temporário até instalar; logs do GitHub conforme política do provedor |
| Controles de segurança | HTTPS, host de download validado, FileProvider restrito a `updates/` |
| Alto risco? | Não |
| Owner | projeto |

### A007 — Direitos do titular (acesso, correção, exclusão, portabilidade)

| Campo | Valor |
|---|---|
| Slug | `a007-dsar` |
| Finalidade | Atender Art. 18 |
| Base legal | Obrigação legal (Art. 18) |
| Categorias de titulares | Usuários e ex-usuários |
| Dados comuns | os mesmos das atividades anteriores; histórico de atendimento |
| Dados sensíveis | Não |
| Origem / Coleta | Solicitação do titular pelo canal (pendente D2) |
| Sistemas internos | Exportação JSON (PR #15), exclusão via RPC (PR #14); canal manual inexistente |
| Terceiros e Papel Jurídico | Supabase (**Operador**) na execução da exclusão |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); SCCs da Res. 19/2024 |
| Retenção | Prazo do atendimento: ATPP — simplificado em até 15 dias, completo em até 30 dias (Art. 14 da Res. 2/2022) |
| Controles de segurança | Confirmação por texto na exclusão; exportação por SAF sem permissão de armazenamento |
| Alto risco? | Não |
| Owner | projeto |

### A008 — Correção de nome e e-mail

| Campo | Valor |
|---|---|
| Slug | `a008-correcao` |
| Finalidade | Manter dados cadastrais corretos (Art. 18, III) |
| Base legal | Obrigação legal (Art. 18, III) + execução de contrato |
| Categorias de titulares | Usuários autenticados |
| Dados comuns | nome, e-mail |
| Dados sensíveis | Não |
| Origem / Coleta | Edição pelo titular |
| Sistemas internos | Nome só local hoje; `user_metadata` do Supabase não é atualizado (gap PR-10) |
| Terceiros e Papel Jurídico | Supabase (**Operador**) |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); SCCs da Res. 19/2024 |
| Retenção | Enquanto a conta existir |
| Controles de segurança | Sessão autenticada |
| Alto risco? | Não |
| Owner | projeto |

### A009 — Preferências e estado do app

| Campo | Valor |
|---|---|
| Slug | `a009-preferencias` |
| Finalidade | Lembrar tema, modo de armazenamento, onboarding e configuração WebDAV |
| Base legal | Art. 7º, V — execução de contrato ([legal-basis.md](./legal-basis.md#a009--preferências-e-estado-do-app)) |
| Categorias de titulares | Usuários do aparelho |
| Dados comuns | `app_mode`, `theme_mode`, `onboarding_completed`; eventual URL/usuário/senha WebDAV (cofre) |
| Dados sensíveis | Não |
| Origem / Coleta | Escolha do titular |
| Sistemas internos | `SharedPreferences` (não sensível) e `EncryptedSharedPreferences` (credenciais WebDAV) |
| Terceiros e Papel Jurídico | Servidor WebDAV escolhido pelo titular (**Controlador Independente** do próprio servidor) |
| Transferência internacional | Depende do servidor WebDAV do titular |
| Retenção | Até desinstalar/limpar |
| Controles de segurança | Credenciais no Keystore |
| Alto risco? | Não |
| Owner | projeto |

### A010 — Registro de acesso sensível no servidor

| Campo | Valor |
|---|---|
| Slug | `a010-auditoria` |
| Finalidade | Rastrear acesso a dados sensíveis e apoiar resposta a incidente (Art. 46, 48) |
| Base legal | Obrigação legal / legítimo interesse em segurança |
| Categorias de titulares | Usuários da nuvem |
| Dados comuns | evento, ator, alvo, timestamp (sem payload de compra) |
| Dados sensíveis | Não |
| Origem / Coleta | Escrita pelo servidor |
| Sistemas internos | `sensitive_access_audit` (PostgreSQL/Supabase) |
| Terceiros e Papel Jurídico | Supabase (**Operador**) |
| Transferência internacional | Sim — Supabase em `us-east-2` (EUA); SCCs da Res. 19/2024 |
| Retenção | Proposta 12 meses (D4) |
| Controles de segurança | `REVOKE` de escrita por cliente (`privacy-check.sh`) |
| Alto risco? | Não |
| Owner | projeto |

## 2. Inventário de Cookies, SDKs e Telemetria

| Nome / Identificador | Tipo | Finalidade | Papel do Terceiro | Estritamente necessário? | Bloqueado antes do consentimento? |
|---|---|---|---|---|---|
| Nenhum cookie | — | App nativo, sem WebView | — | — | — |
| ML Kit Barcode Scanning | SDK on-device | Ler QR Code | Fornecedor de SDK; processamento no aparelho, sem envio ao Google | Sim | N/A |
| CameraX | API de plataforma | Captura do QR | Próprio | Sim | N/A |
| Ktor/OkHttp | Cliente HTTP | Chamadas ao Supabase, SEFAZ e GitHub | Próprio | Sim | N/A |
| Nenhum push token | — | Sem FCM/APNs | — | — | — |
| Nenhum GAID/IDFA | — | Sem identificador de publicidade | — | — | — |
| Nenhuma localização | — | Sem permissão de localização | — | — | — |
| Nenhum crash reporting de terceiro | — | Sem Sentry/Firebase Crashlytics | — | — | — |

## 3. Triagem de alto risco (Res. 2/2022, Art. 4º)

| Atividade | Critério geral | Critério específico | Conclusão |
|---|---|---|---|
| A002 / A005 | Escala atual modesta; impacto significativo possível por inferência de saúde | Nenhum critério específico cumulativo hoje | Não obrigatório; **RIPD preventivo recomendado** para analytics |

## 4. Checklist de qualidade

- [x] Toda tabela com dado pessoal vinculada a uma atividade
- [x] SDKs, permissões e telemetria inventariados (nenhum tracker de terceiro)
- [x] Cada terceiro classificado por papel jurídico
- [x] Menores sinalizados: acesso possível, sem aferição de idade; ECA Digital em L7
- [x] Teste cumulativo do Art. 4º aplicado sem atalho numérico

## 5. Pendências que este mapa não resolve

- Base legal definitiva por atividade (L3).
- Região do Supabase e mecanismo de transferência (D5).
- Prazos de retenção (D4).
- k mínimo dos agregados (D6).
