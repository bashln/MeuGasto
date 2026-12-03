# Backlog de Implementação NFC-e

Este documento mantém o backlog técnico para evoluir a importação de NFC-e. O estado oficial de cobertura por UF fica exclusivamente em [`AGENTS.md`](../../AGENTS.md); não duplique a lista de estados neste arquivo.

## Estado consolidado

- [x] Fluxo base de importação via QR Code
- [x] Allowlist HTTPS para URLs por UF
- [x] Validação e sanitização de payload NFC-e
- [x] Compra importada como somente leitura
- [x] Testes base de serviço e validações
- [x] Arquitetura modular e contrato comum por família de layout
- [x] Cobertura inicial com fixtures: RS, RJ, ES, PE, SC, SP
- [x] Fallback WebView on-device para portais com WAF/JS/captcha

## Arquitetura e isolamento por UF

- [x] Registry central tipado com metadados por UF, incluindo cUF, hosts e fetch mode.
- [x] Contrato único `NfceHtmlParser` por família de layout.
- [x] Motor `NfceScraperEngine` resolvendo a UF pela chave de acesso.
- [x] Remoção das estratégias por estado.
- [x] Resolução por cUF com validação de host da UF.

## Segurança e robustez

- [x] Allowlist estrita de host e redirect por UF, HTTPS obrigatório.
- [x] Detecção de bloqueio por status e por marcador de corpo (WAF, JS, captcha).
- [x] WebView sem acesso a arquivo, sem mixed content e navegação limitada à UF.
- [x] Fallback WebView somente quando o GET-first falhar por restrição externa.

## Qualidade de dados

- [ ] Padronizar o contrato de extração de itens, data/hora e estabelecimento.
- [ ] Validar a coerência entre quantidade, preço unitário e total com tolerância definida.
- [x] Extrair total de itens, desconto declarado e forma de pagamento.

## Testes

- [ ] Criar testes de contrato comuns para toda UF.
- [x] Versionar fixtures por família de layout e golden tests de parser.
- [x] Expandir testes de roteamento, segurança de URL/host e fallback.

## Operação e documentação

- [ ] Definir telemetria mínima de importação sem dados sensíveis.
- [ ] Criar relatório agregado de taxa de sucesso por UF.
- [ ] Documentar playbook e checklist de PR para adicionar uma UF.
- [ ] Atualizar o estado oficial em `AGENTS.md` após validação de uma UF.

## Histórico

- 2026-05-16: checklist inicial consolidado.
- 2026-05-16: estratégia de webscraper para RJ adicionada como piloto.
- 2026-05-17: RJ adotou GET-first com fallback WebView como processo secundário devido ao anti-bot TSPD.
- 2026-12-03: arquitetura multiestado por família de layout, fallback WebView on-device e fixtures RS/RJ/ES/PE/SC/SP.
- 2026-11-30: adicionado modal visível de verificação humana em WebView quando o GET-first encontra desafio anti-bot (Cloudflare Turnstile, reCAPTCHA, hCaptcha ou TSPD).
