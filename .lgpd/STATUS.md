# LGPD Privacy Engineering Status

**Projeto**: MeuGasto (app Android de controle de gastos a partir de NFC-e)
**Cenário**: C (Híbrido) — base em produção v0.5.8.0 + features novas em desenvolvimento
**Enquadramento declarativo**: ATPP — Res. CD/ANPD nº 2/2022 (sujeito a verificação de alto risco)
**Início**: 2026-11-24
**Última atualização**: 2026-12-03
**Encarregado / Canal**: Rota B — ATPP dispensado de Encarregado formal. Canal: `lnbash93@gmail.com`. Política publicada em `https://bashln.github.io/MeuGasto/privacidade.html` desde 2026-12-03. Ver `.lgpd/encarregado.md`.

## Escopo verificado vs. fora do repositório

- **Verificado no código**: schema Room (`mobile/app/src/main/kotlin/com/prati/meugasto/data/local/database/`), cliente Supabase (`data/remote/supabase/`), manifesto e permissões, preferências, migrations SQL (`supabase/migrations/`), manifesto de release (`.github/workflows/`), documentação (`SECURITY.md`, `docs/`).
- **Requer validação externa**: contratos com operadores (Supabase, GitHub), configurações de produção fora de IaC, processo humano de atendimento a titulares, revisão jurídica dos artefatos. Região do Supabase descoberta via CLI: `us-east-2` (EUA) — D5 resolvido em 2026-11-24.

## Pipeline atual

- [x] L0 — Setup e enquadramento
- [x] L1 — Legacy retrofit (discovery + gaps)
- [x] L2 — Data mapping (10 atividades, 0 trackers de terceiro)
- [x] L3 — Legal basis (proposta; validação jurídica pendente em D3)
- [x] L4 — Encarregado / canal ATPP (canal: `lnbash93@gmail.com`, política publicada em 2026-12-03)
- [x] L5 — Vendors, DPA e transferência internacional (5 fornecedores, 2 fichas de transferência)
- [ ] L2 — Data mapping
- [ ] L3 — Legal basis
- [ ] L4 — Encarregado / canal ATPP
- [ ] L5 — Vendors + DPA + transferência internacional
- [ ] L6 — Retenção + anonimização
- [ ] L7 — ECA Digital + consent ledger (quando aplicável)
- [ ] L8 — Criptografia + audit logging
- [ ] L9 — DSAR
- [ ] L10 — Incident response
- [ ] L11 — ROPA (checkpoint)
- [ ] L12 — RIPD (checkpoint)
- [ ] L13 — Política de privacidade (checkpoint)
- [ ] L14 — STATUS final + gaps residuais

## Triagem ECA Digital

App público, cadastro aberto, sem aferição de idade. Não é direcionado a menores e não está em categoria presumida pelo Guia ANPD (não é rede social, jogo, conteúdo adulto, IA generativa nem e-commerce de itens proibidos a menores). Aplicar o teste cumulativo do Art. 1º, parágrafo único da Lei 15.211/2025 em `L7` e registrar a conclusão. Nenhum controle de idade implementado hoje.

## Artefatos gerados

- `.lgpd/STATUS.md` — este arquivo, 2026-11-24
- `.lgpd/discovery.md` — discovery técnico reverso, 2026-11-24
- `.lgpd/gaps.md` — matriz de gaps e priorização, 2026-11-24
- `.lgpd/data-map.md` — v1, 10 atividades e inventário de SDKs, 2026-11-24
- `.lgpd/legal-basis.md` — bases propostas por atividade, 2026-11-24
- `.lgpd/lia/a010-auditoria.md` — LIA do log de acesso sensível, 2026-11-24
- `.lgpd/encarregado.md` — rota ATPP e canal obrigatório, 2026-11-24
- `.lgpd/vendors/` — 5 fichas + checklist de DPA, 2026-11-24
- `.lgpd/transfers/` — Supabase e GitHub nos EUA, 2026-11-24

## Gaps abertos

Ver `.lgpd/gaps.md`. Resumo: 4 P0 de governança/direitos (política, canal, DSAR manual, retenção), 6 P1 técnicos, 2 P2 de maturidade.

## Remediação já em PR (não mergeada)

O trabalho anterior a esta skill está em PRs abertos contra `dev`: #13 (auditoria + plano), #14 (exclusão de conta), #15 (exportação), #16 (PII criptografada), #17 (guardrail chave NFC-e), #18 (backup/extraction rules + ADR 0002). O diagnóstico abaixo descreve o trunk (`dev`), não os PRs.

## Próximo passo

Assinar DPA/SCCs com Supabase e GitHub e definir a URL pública da política. Depois, retenção e anonimização (`L6`), que dependem de D4 e D6.
