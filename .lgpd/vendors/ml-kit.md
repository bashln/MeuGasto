# ML Kit Barcode Scanning — Ficha de fornecedor

**Papel jurídico**: Fornecedor de SDK on-device; não trata PII em nome do controlador
**Tier**: Baixo
**Evidência**: `mobile/app/build.gradle.kts` (`libs.mlkit.barcode.scanning`), `ui/screens/scanner/`

## Dados tratados

- O frame da câmera é processado **no aparelho** para decodificar o QR Code.
- **Confirmado**: nenhum frame, imagem ou payload é enviado ao Google pelo app.
- O SDK pode coletar telemetria de diagnóstico do próprio SDK; verificar os termos na versão usada.

## Due diligence

- [x] Processamento local, sem upload de imagem.
- [x] Permissão apenas `CAMERA`; microfone bloqueado no manifesto.
- [ ] Revisar os termos do ML Kit na atualização de dependência para confirmar que não há coleta de dados de uso.
