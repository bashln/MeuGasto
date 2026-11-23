# Gap analysis e plano de remediação — MeuGasto

**Data:** 2026-11-24
**Base:** `dev` (`466b792`), discovery em `.lgpd/discovery.md`
**Enquadramento:** ATPP (Res. CD/ANPD nº 2/2022), cenário híbrido

## Matriz de gaps

| Dimensão | Status | Evidência observada | Tipo de pendência |
| --- | --- | --- | --- |
| Inventário de dados e SDKs | `PARCIAL` | `.lgpd/discovery.md`; nenhum SDK de terceiro no app | Técnica + Governança |
| Base legal por atividade | `GAP` | Nenhum registro; analytics roda sem base declarada | Jurídica + Governança |
| Encarregado ou canal ATPP (Art. 11 Res. 2/2022) | `GAP` | Sem e-mail/canal de privacidade em texto público | Organizacional + Web |
| DSAR: acesso, correção, exclusão, portabilidade (Art. 18) | `PARCIAL` | Correção de nome só local; exclusão e exportação existem apenas em PRs #14/#15 | Técnica + Operacional |
| Ledger de consentimento | `GAP` | Nenhum registro de consentimento; analytics sem opt-in | Técnica |
| Criptografia em trânsito e em repouso | `PARCIAL` | TLS em todas as chamadas; tokens no Keystore; PII de perfil em claro (PR #16); sem criptografia de banco | Técnica / Infra |
| Trilha de auditoria sem PII em claro | `PARCIAL` | `sensitive_access_audit` só no banco; sem log de eventos de titular | Técnica |
| Retenção, bloqueio e backups | `GAP` | Nenhum prazo ou expiração para compras, rascunhos, analytics | Técnica + Jurídica |
| Terceiros por papel + DPAs (Art. 39) | `GAP` | Supabase e GitHub sem DPA versionado no repo | Contratual / Jurídica |
| Transferência internacional (Art. 33) | `PARCIAL` | Supabase em `us-east-2` (EUA), GitHub nos EUA; exige SCCs da Res. 19/2024 | Contratual + Infra |
| Runbook e registro de incidentes (Res. 15/2024) | `GAP` | Nenhum runbook; `SECURITY.md` cobre só reporte de vulnerabilidade | Operacional + Governança |
| ECA Digital (Lei 15.211/2025) | `VALIDAÇÃO EXTERNA NECESSÁRIA` | Sem aferição de idade; produto fora de categoria presumida; teste do Art. 1º, § único pendente | Técnica + Produto |

## P0 — bloqueadores (engenharia)

1. **Canal do titular e identificação do controlador** — depende de D1/D2. Sem isso, art. 9º e Art. 11 da Res. 2/2022 não são atendidos. Trabalho já planejado nos PRs #13 (plano) e futuro PR-01.
2. **Exclusão de conta e exportação** — implementadas nos PRs #14 e #15, aguardando merge e validação em staging/aparelho.
3. **Analytics sem transparência e sem opt-out** — `run_analytics_aggregation` lê compras de todos os usuários da nuvem sem aviso no app. Enquanto D3 não decidir a base legal, a agregação não deve rodar em produção.
4. **Retenção indefinida** — compras, rascunhos e agregados sem prazo (art. 15/16). Depende de D4.
5. **Runbook de incidente** — Res. 15/2024 exige registro de 5 anos e comunicação em 3 dias úteis (6 para ATPP elegível). Não existe procedimento.

## P1 — fundamentos (engenharia)

6. PII de perfil em claro — PR #16 resolve.
7. Chave NFC-e retida até o upload — guardrail no PR #17; migração defensiva 7→8 fica a critério do operador.
8. Backup/transferência de dados — PR #18 adiciona `dataExtractionRules`.
9. Correção de nome/e-mail propagada ao backend — planejado como PR-10.
10. HMAC fail-closed e versão do hash — planejado como PR-09; depende do segredo `app.hmac_secret`.
11. Ledger de consentimento — só se D3 = consentimento.

## P2 — maturidade

12. Criptografia em nível de coluna no Supabase e crypto-shredding — avaliado e adiado no plano.
13. Anonimização formal dos agregados (k dinâmico, supressão de buckets) — hoje k=5 fixo; proposta k=10 (D6).
14. `FLAG_SECURE` — ADR 0002 proposto; depende de D9.

## Ações fora do repositório (não executáveis por agente)

- D1: identidade do controlador (razão social/CPF, endereço, contato).
- D2: encarregado nominal ou decisão de canal ATPP.
- D3: base legal por finalidade, com validação jurídica.
- D4: prazos de retenção aprovados.
- D5 (resolvido): Supabase em `us-east-2`; falta assinar DPA e SCCs da Res. 19/2024.
- D6: aprovação de k mínimo.
- D9: decisão sobre `FLAG_SECURE`.
- DPAs assinados com Supabase e GitHub.
- Revisão jurídica de ROPA, RIPD e política antes de publicação.
- Backup e janela de deploy para produção.

## Próximo passo

Checkpoint L1 aprovado → `L2` (`lgpd-data-mapping`) consolidando `.lgpd/data-map.md`, com papéis por terceiro e fluxo de dados por atividade.
