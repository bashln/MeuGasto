# Fornecedores e Terceiros — Índice

**Data**: 2026-11-24
**Base**: `.lgpd/discovery.md` e `.lgpd/data-map.md`
**Regra**: papel jurídico classificado pela operação concreta, não pelo contrato que o fornecedor gostaria de impor.

| Fornecedor | Papel | Tier | Ficha |
|---|---|---|---|
| Supabase (Auth + Postgres + RLS) | Operador | Crítico | [supabase.md](supabase.md) |
| GitHub (Releases API + hospedagem do repo) | Operador | Médio | [github.md](github.md) |
| Portais SEFAZ estaduais | Controlador Independente (fonte pública) | Baixo (sem relação contratual) | [sefaz.md](sefaz.md) |
| Google Play (se o APK for publicado lá) | Operador da loja | Médio | [google-play.md](google-play.md) |
| ML Kit Barcode Scanning | Fornecedor de SDK on-device, sem tratamento de PII pelo Google | Baixo | [ml-kit.md](ml-kit.md) |

## Instrumentos exigidos

- **Operador com PII** → DPA vigente (assinado ou adendo público vinculante) + controles do Art. 46 + capacidade de eliminar/propagar (Art. 18, § 6º).
- **Controlador Independente** → base legal do compartilhamento, transparência na política e delimitação de responsabilidades; não se impõe subordinação de operador.
- **Transferência internacional** → decisão de adequação (Res. 32/2026) ou cláusulas-padrão (Res. 19/2024) ou outra hipótese do Art. 33.

Checklist de due diligence: [dpa-checklist.md](dpa-checklist.md).
