# Google Play — Ficha de fornecedor

**Papel jurídico**: Operador da loja (quando o app é distribuído por lá)
**Tier**: Médio
**Status**: `VALIDAÇÃO EXTERNA NECESSÁRIA` — o repositório distribui APK pelo GitHub Releases; não há evidência de publicação na Play Store.

## Dados tratados (se publicado)

| Categoria | Exemplos |
|---|---|
| Instalação e dispositivo | modelo, versão do Android, ID de instalação |
| Diagnóstico | relatórios de crash e ANR do Android vitals |
| Conta | e-mail da conta Google usada na compra/instalação |

## Due diligence

- [ ] Confirmar se existe listagem na Play Store.
- [ ] Se existir, revisar o Data Safety form: ele precisa bater com o mapa de dados (sem coleta de localização, contatos, publicidade).
- [ ] Declarar exclusão de dados na Play Data Safety, coerente com o PR #14.
- [ ] DPA/termos do Google Play aceitos e arquivados.

## Observação

Mesmo sem Play Store, o Android em si pode reportar crash ao sistema. Isso é do SO, não do app, e não envia dados de compra.
