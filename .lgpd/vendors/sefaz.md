# Portais SEFAZ estaduais — Ficha de fornecedor

**Papel jurídico**: Controlador Independente (sistema fiscal estadual; fonte pública)
**Tier**: Baixo (sem relação contratual com o MeuGasto)
**Evidência**: `domain/nfce/strategies/RjNfceStrategy.kt`, `RsNfceStrategy.kt`

## Dados tratados

- O app consulta a página pública da NFC-e a partir da URL do QR Code lida pelo titular.
- O portal devolve itens, valores, mercado, CNPJ, data e, quando a nota foi emitida com CPF, o CPF do consumidor no HTML.
- **Confirmado**: nenhum parser do app lê CPF (`NfceModels.kt` não tem campo de CPF).
- **Risco com evidência**: se rascunhos passarem a persistir o HTML bruto, o CPF pode entrar no banco local.

## Due diligence

- [x] Nenhum cadastro, token ou credencial é enviado ao portal.
- [x] Consulta só ocorre por ação do titular sobre o próprio documento.
- [ ] Se o fluxo de rascunho for ativado, aplicar redação de CPF e da chave antes de persistir.

## Observação jurídica

Não há contrato possível com o portal estadual: ele é controlador do sistema fiscal, não operador do app. A transparência na política deve declarar que a leitura consulta o portal público do estado.
