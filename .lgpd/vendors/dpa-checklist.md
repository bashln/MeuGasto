# Checklist de due diligence e DPA

Use por fornecedor. Marque apenas o que foi verificado com documento ou configuração, não com suposição.

## 1. Enquadramento

- [ ] Papel jurídico efetivo identificado (operador / controlador independente / conjunto / sem acesso).
- [ ] Tier de risco atribuído e revisão agendada.
- [ ] Fluxo de dados que chega ao fornecedor descrito no `.lgpd/data-map.md`.

## 2. Contrato (operador com PII)

- [ ] DPA assinado ou adendo público vinculante identificado por URL e versão.
- [ ] Instruções de tratamento documentadas (finalidade, categorias, duração).
- [ ] Confidencialidade e obrigação de segurança (Art. 46).
- [ ] Suboperadores listados e com fluxo de aprovação.
- [ ] Apoio ao atendimento de titulares (Art. 18) e à exclusão/propagação (Art. 18, § 6º).
- [ ] Notificação de incidente ao controlador em prazo compatível com os 3 dias úteis da Res. 15/2024.
- [ ] Devolução ou eliminação ao término.

## 3. Transferência internacional

- [ ] País/região de processamento confirmado (não presumido).
- [ ] Decisão de adequação aplicável (Res. 32/2026 cobre UE/EEE).
- [ ] Se fora de adequação: cláusulas-padrão da Res. 19/2024 anexadas, ou outra hipótese do Art. 33.
- [ ] Avaliação de risco da transferência registrada em `.lgpd/transfers/`.

## 4. Segurança verificável

- [ ] TLS em trânsito.
- [ ] Criptografia em repouso declarada pelo provedor.
- [ ] Controle de acesso e MFA na conta administrativa.
- [ ] Certificações vigentes (SOC 2 / ISO 27001) conferidas na data.
- [ ] Retenção de backup e prazo de eliminação conhecidos.

## 5. Saída

- [ ] Pendências registradas em `.lgpd/gaps.md`.
- [ ] Bloqueio de produção avaliado quando falta vínculo contratual ou mecanismo de transferência.
