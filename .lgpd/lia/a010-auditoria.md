# LIA — Registro de acesso sensível (A010)

**Atividade**: A010 — Registro de acesso sensível
**Base avaliada**: Art. 7º, IX da LGPD (legítimo interesse do controlador)
**Data**: 2026-11-24
**Status**: proposta técnica; validação jurídica pendente

## 1. Teste de legitimidade

**Interesse**: detectar e investigar acesso indevido a dados de compras e perfis, e demonstrar diligência de segurança (Art. 46) em caso de incidente (Art. 48).

**Legítimo?** Sim. É interesse próprio do controlador e também do titular, que se beneficia de resposta rápida a vazamento. Não há finalidade comercial, publicitária ou de perfilamento.

## 2. Necessidade e proporcionalidade

- O log guarda **evento, ator, alvo e timestamp**, não o conteúdo da compra.
- Não há dado sensível no log.
- A escrita é restrita ao servidor; cliente não escreve nem lê (`REVOKE` em `sensitive_access_audit`).
- Alternativa menos intrusiva: nenhum log. Rejeitada porque impede provar a extensão de um incidente.

## 3. Balanceamento com direitos do titular

- Dado de baixo risco (metadado de acesso), retenção curta (proposta: 12 meses — D4).
- Não alimenta decisão automatizada, marketing ou score.
- Titular pode pedir informação sobre o tratamento (Art. 18, I) e a política deve citar a finalidade.

**Conclusão**: não prevalecem direitos e liberdades fundamentais do titular sobre o interesse de segurança. Base adequada, condicionada a retenção definida e transparência na política.

## 4. Salvaguardas exigidas

- Retenção máxima aprovada em D4.
- Acesso ao log restrito a papel administrativo.
- Sem PII de compra no payload.
- Inclusão da finalidade na política de privacidade (L13).
