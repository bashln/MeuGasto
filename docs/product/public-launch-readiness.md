# Prontidão para lançamento público

O app deixa de ser pessoal e passa a ser divulgado ao público. Este documento
define o que precisa estar verdadeiro antes da divulgação e o que o app promete
hoje.

## Regra de ouro

Nenhuma tela, loja ou post promete mais do que [NfceCoverage] entrega. A fonte
única é `mobile/app/src/main/kotlin/com/prati/meugasto/domain/nfce/NfceCoverage.kt`,
derivada do catálogo de portais. Texto de loja, onboarding e Ajustes devem citar
"cobertura por estado", nunca "todos os estados".

## O que já está no app

- Aviso único de lançamento na tela inicial, uma vez por versão instalada.
- Tela `Ajustes → Cobertura da NFC-e` com três grupos: funciona hoje, em teste,
  ainda não.
- Onboarding explica que cada estado tem o próprio portal e que a cobertura
  cresce aos poucos.
- Erro de estado não suportado diz o que fazer em vez de falhar em silêncio.
- Canal de suporte no app (Ajustes e Cobertura) e política de privacidade
  publicada em `site/privacidade.html`, aberta por Ajustes.
- Nenhum dado da nota sai do aparelho; CPF e nome do consumidor não são lidos.

## Antes de divulgar (P0)

| Item | Estado | Depende de |
| --- | --- | --- |
| Canal de suporte público (`lnbash93@gmail.com`) | pronto | app, site e política |
| Política de privacidade publicada e linkada no app e na loja | pronto (revisão jurídica recomendada) | `site/privacidade.html` |
| Texto da loja sem promessa de cobertura nacional | pronto | `docs/product/store-listing.md` |
| Validação em nota real de ES, PE, SC e SP | pendente | nota real de cada estado |
| Versão e `versionCode` atualizados com release assinada | pendente | fluxo de release |
| Aviso de que o app não substitui o cupom fiscal | pronto | tela de cobertura e loja |
| Sincronizar canal/URL nos artefatos LGPD (`.lgpd/encarregado.md`) | pendente | branch `lgpd/auditoria-skill` |

## Depois do lançamento (P1)

- Botão "Não consegui ler minha nota" no erro, com relatório sem PII (estado,
  versão, tipo de falha; nunca chave, HTML ou CNPJ).
- Consulta por chave de acesso digitada, com captcha resolvido no WebView.
- Cobertura para PR, MA, BA, MG, GO e demais estados, um por vez, com fixture.
- Central de ajuda contextual no erro de UF não suportada.
- Telemetria opt-in e agregada, alinhada ao k-anonymity já existente.

## Riscos de frustração e mitigação

| Risco | Mitigação no app |
| --- | --- |
| "Comprei e não consigo ler" | aviso antes, lista de estados e mensagem honesta no erro |
| "Funcionava e parou" | texto explica que o portal da SEFAZ muda e a leitura depende de atualização |
| "Onde estão meus dados?" | modo local explícito em Ajustes e na cobertura |
| "É grátis? Vai virar pago?" | não prometer preço no onboarding; decisão futura do dono |
| "Não tem meu estado" | lista de pendentes e convite a acompanhar atualizações |

## Critério de saída

Divulgação pública só começa quando:

1. canal de suporte existe e responde (feito: e-mail no app, site e política);
2. política de privacidade está publicada e linkada (feito; revisão jurídica recomendada antes do Play);
3. texto da loja e onboarding foram revisados contra `NfceCoverage` (feito no papel; revisar no dia);
4. release assinada tem `versionCode` novo;
5. pelo menos um estado além de RS/RJ foi validado com nota real.
