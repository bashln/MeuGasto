# Governança de Encarregado / Canal de Privacidade

**Regime adotado**: Rota B — ATPP de baixo risco, dispensado de Encarregado formal, com canal de comunicação obrigatório (Res. CD/ANPD nº 2/2022, Art. 11, § 1º)
**Data de formalização**: 2026-11-24 (canal definido; URL pública ainda pendente)
**Ressalva**: a dispensa só vale enquanto o tratamento não for de alto risco (teste cumulativo do Art. 4º da Res. 2/2022). O mapa de dados sinalizou analytics (A005) para RIPD preventivo; se o RIPD concluir alto risco, a Rota A passa a ser obrigatória.

## Situação atual (verificada no código)

- Não existe e-mail ou formulário de privacidade no app nem no repositório.
- `SECURITY.md` só cobre reporte de vulnerabilidade, não direitos do titular.
- **Isto é um P0**: sem canal, o Art. 11, § 1º da Res. 2/2022 e o Art. 9º da LGPD não são atendidos, mesmo com a dispensa de Encarregado.

## Canal Público de Comunicação (obrigatório)

| Item | Valor |
|---|---|
| E-mail dedicado | `bashln.unusable270@aleeas.com` (alias que encaminha para a caixa pessoal do responsável) |
| Formulário / portal | não haverá; o e-mail é o canal |
| URL pública de divulgação | pendente — GitHub Pages ou blob da política na tag de release (decisão do operador) |
| Prazo de resposta (ATPP) | simplificado em até 15 dias; completo em até 30 dias (Art. 14 da Res. 2/2022) |

## Atribuições mínimas do canal (mesmo sem Encarregado formal)

1. Receber e registrar pedidos de acesso, correção, exclusão, portabilidade e informação (Art. 18).
2. Encaminhar pedidos de exclusão/exportação para os mecanismos do app (PRs #14 e #15) e para o Supabase quando necessário.
3. Registrar incidentes e acionar o runbook (L10).
4. Responder à ANPD quando contatado.

## Se a Rota A for necessária depois

- Designação por documento escrito, datado e assinado (Res. 18/2024, Art. 3º).
- Substituto formal (Art. 5º).
- Avaliação de conflito de interesse (Arts. 2º, II e 17–19).
- Divulgação de nome completo e canal em local de destaque (Art. 9º).

## Próximo passo

D2 (parcial): e-mail definido. Falta escolher a URL pública estável. Depois disso, o canal entra na política (L13), no app (PR-02) e no fluxo DSAR (L9).
