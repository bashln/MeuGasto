# Supabase — Ficha de fornecedor

**Papel jurídico**: Operador (Art. 39)
**Tier**: Crítico
**Serviços usados**: PostgreSQL, Auth (GoTrue), RLS, API REST
**Evidência**: `supabase/migrations/`, `data/remote/supabase/SupabaseApi.kt`, `docs/security/supabase-remote-security-follow-up.md`

## Dados tratados

| Categoria | Exemplos | Base no mapa |
|---|---|---|
| Identificação e contato | e-mail, `user_id`, hash de senha | A001 |
| Financeiros | compras, itens, valores, mercado | A002 |
| Metadados | chave NFC-e transitória, hash SHA-256 | A002/A003 |
| Agregados | tabelas `analytics_*` | A005 |
| Auditoria | `sensitive_access_audit` | A010 |

## Transferência internacional

- Região real: **`us-east-2` (Ohio, EUA)**, descoberta via `supabase projects list` e `supabase/.temp/linked-project.json`.
- Mecanismo: cláusulas-padrão da **Res. CD/ANPD nº 19/2024**, Anexo II. A decisão de adequação da Res. 32/2026 cobre UE/EEE, não os EUA.
- Ficha: [../transfers/supabase-us.md](../transfers/supabase-us.md).

## Due diligence

- [ ] DPA do Supabase aceito/assinado e arquivado fora do repositório.
- [ ] Cláusulas-padrão da Res. 19/2024 anexadas ou referenciadas no DPA.
- [ ] Confirmar região do projeto em produção no dashboard (evidência de CLI registrada).
- [x] RLS por `auth.uid()` nas tabelas de usuário.
- [x] `REVOKE` de `anon`/`authenticated` nas tabelas analíticas e no log de auditoria.
- [x] Rate limit de escrita autenticada no banco.
- [x] `SECURITY DEFINER` com `search_path` fixo.
- [ ] Confirmar retenção de backups do plano Supabase e prazo de restauração.
- [ ] Confirmar exclusão efetiva em backups após pedido do titular (Art. 18, § 6º) — política do provedor.
- [ ] Habilitar MFA na conta Supabase que administra o projeto.

## Riscos

- **Confirmado**: dados de compra em jurisdição sem adequação; exige SCCs.
- **Risco com evidência**: backups gerenciados podem reter dados após exclusão da conta; o prazo do plano precisa ser documentado na política.
- **Hipótese não verificada**: configuração real de RLS na instância viva (não testada nesta VPS).
