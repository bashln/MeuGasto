# GitHub — Ficha de fornecedor

**Papel jurídico**: Operador (distribuição e hospedagem do repositório)
**Tier**: Médio
**Serviços usados**: API pública de releases, hospedagem do código, downloads de APK
**Evidência**: `update/InAppUpdateManager.kt`, `.github/workflows/release.yml`

## Dados tratados

| Categoria | Exemplos | Base no mapa |
|---|---|---|
| Metadados técnicos | IP e user-agent na consulta à API, versão instalada | A006 |
| Artefato | APK assinado baixado pelo usuário | A006 |

Não recebe e-mail, compras, itens nem identificadores de conta do app.

## Transferência internacional

- GitHub.com processa nos **EUA**; exige mecanismo do Art. 33 → cláusulas-padrão da Res. 19/2024.
- Ficha: [../transfers/github-us.md](../transfers/github-us.md).

## Due diligence

- [ ] DPA padrão do GitHub (Data Protection Agreement) aceito e arquivado.
- [ ] Confirmar que o repositório é público e não contém dado pessoal de usuário.
- [x] Download restrito a host oficial validado no código.
- [x] FileProvider restrito a `updates/`.
- [ ] Confirmar que releases não embutem `SUPABASE_ANON_KEY` de produção além do público esperado.

## Riscos

- **Confirmado**: transferência internacional sem adequação; SCCs necessárias.
- **Baixo**: a API de releases recebe apenas metadados de rede.
