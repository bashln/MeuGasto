# Transferência internacional — Supabase (EUA)

**Fornecedor**: Supabase Inc. (Operador)
**Região de processamento**: `us-east-2` — Ohio, EUA
**Evidência**: `supabase projects list` + `supabase/.temp/linked-project.json` (2026-11-24)
**Mecanismo**: cláusulas-padrão da **Res. CD/ANPD nº 19/2024** (Anexo II), via DPA do fornecedor

## 1. Enquadramento

Os EUA não têm decisão de adequação da ANPD. A Res. 32/2026 cobre UE/EEE, não os EUA. Portanto, a transferência precisa de hipótese do Art. 33 da LGPD — aqui, cláusulas contratuais específicas (Art. 33, II, b).

## 2. Dados transferidos

- Conta: e-mail, `user_id`, hash de senha.
- Compras: mercado, CNPJ, data, valores, itens.
- Metadados: chave NFC-e transitória e hash.
- Agregados analíticos e log de auditoria.

Nenhum dado sensível do Art. 11 é coletado por categoria. Itens podem revelar saúde por inferência.

## 3. Avaliação de risco

| Risco | Nível | Mitigação |
|---|---|---|
| Acesso governamental estrangeiro | Médio | SCCs, criptografia em trânsito, minimização |
| Reidentificação de agregados | Médio | k=10 proposto (D6), sem `user_id` nas tabelas finais |
| Retenção em backup após exclusão | Médio | documentar prazo do plano na política |
| Vazamento por configuração de RLS | Médio | RLS + testes de segurança + `REVOKE` |

## 4. Ações

- [ ] Aceitar/assinar o DPA do Supabase com SCCs e arquivar fora do repo.
- [ ] Registrar versão e data do adendo.
- [ ] Confirmar se há opção de região brasileira no plano atual (`sa-east-1`) e avaliar migração como redução de risco — não é obrigação legal.
- [ ] Informar a transferência na política de privacidade (Art. 9º, VI).
