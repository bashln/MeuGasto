# Bases Legais por Atividade de Tratamento

**Última atualização**: 2026-11-24
**Status**: proposta técnica — validação jurídica pendente (decisão D3 do plano de remediação)
**Enquadramento**: ATPP (Res. CD/ANPD nº 2/2022)

Regra aplicada: cada atividade recebe a hipótese por finalidade concreta, não para "o banco inteiro". Onde o titular não pode recusar sem perder o serviço pedido, não se usa consentimento (Art. 8º, § 5º).

## A001 — Cadastro e autenticação de conta

- **Finalidade**: criar e autenticar a conta opcional de nuvem.
- **Dados**: e-mail, senha (hash), `user_id`, nome de exibição, tokens.
- **Sensíveis?** Não.
- **Menores?** Adolescentes 12–17 (acesso possível, sem aferição de idade).
- **Base legal**: Art. 7º, V — execução de contrato a pedido do titular.
- **Justificativa**: sem a conta o serviço de sincronização não existe; consentimento seria revogável e derrubaria o serviço que o titular pediu.
- **Melhor interesse**: ver bloco único ao final; nenhum dado além do necessário para autenticar.

## A002 — Sincronização de compras e itens

- **Finalidade**: guardar histórico e permitir uso em mais de um aparelho.
- **Dados**: compras, itens, mercados, `user_id`, chave NFC-e transitória e hash.
- **Sensíveis?** Não por categoria; itens podem revelar saúde por inferência.
- **Menores?** Adolescentes (acesso possível).
- **Base legal**: Art. 7º, V — execução de contrato.
- **Justificativa**: é o núcleo do serviço contratado; o titular escolhe o modo nuvem.
- **Melhor interesse**: minimização (sem contato, sem localização, sem perfil comportamental).

## A003 — Leitura de NFC-e

- **Finalidade**: extrair itens e valores do QR Code escolhido pelo titular.
- **Dados**: chave de acesso, itens, valores, mercado, HTML do portal.
- **Sensíveis?** Não coletados pelo parser (sem CPF, sem saúde).
- **Menores?** Não específico.
- **Base legal**: Art. 7º, V — execução do serviço pedido.
- **Justificativa**: a leitura só acontece por ação do titular sobre o próprio documento fiscal.
- **Nota**: portais SEFAZ são controladores independentes do sistema fiscal; o app apenas consulta.

## A004 — Armazenamento local-first e listas

- **Finalidade**: operar sem conta e sem rede; organizar listas e comparação.
- **Dados**: compras, itens, listas, rascunhos, preferências.
- **Sensíveis?** Não.
- **Menores?** Adolescente possível.
- **Base legal**: Art. 7º, V quando há conta; no uso 100% local sem conta, o tratamento ocorre no aparelho do titular e fica fora do escopo do controlador (não há recebimento pelo MeuGasto).
- **Justificativa**: distinguir os dois modos evita declarar controladoria sobre dado que nunca sai do aparelho.
- **Melhor interesse**: dado no sandbox do app, sem transmissão.

## A005 — Analytics agregado de preços

- **Finalidade**: inteligência coletiva de preços; finalidade secundária.
- **Dados**: preço por item, mercado, cidade, estado, data; `user_id` só para contagem distinta.
- **Sensíveis?** Não nas tabelas finais; derivável de itens específicos.
- **Menores?** Agregado, mas inclui contribuições de eventuais adolescentes.
- **Base legal proposta**: Art. 7º, I — consentimento livre, informado e inequívoco, opt-in no app antes do primeiro upload, com revogação que exclui a contribuição.
- **Justificativa**: é finalidade secundária, não necessária para o serviço; consentimento é a base que devolve controle ao titular e combina com opt-out real.
- **Alternativa registrada**: Art. 7º, IX com LIA e opt-out. Só entra se D3 mudar para legítimo interesse; nesse caso exige `.lgpd/lia/a005-analytics.md` e RIPD.
- **Melhor interesse**: para adolescentes, opt-in explícito e agregado sem identificação reduzem exposição a perfilamento; nenhuma publicidade é veiculada.

## A006 — Atualização in-app

- **Finalidade**: verificar e instalar versões novas.
- **Dados**: IP e user-agent na API do GitHub, versão instalada.
- **Sensíveis?** Não.
- **Base legal**: Art. 7º, V — execução de contrato (entrega e manutenção do serviço).
- **Justificativa**: atualização é parte do serviço distribuído; não há perfilamento.
- **Transferência**: GitHub e Supabase nos EUA (`us-east-2`); exige mecanismo do Art. 33 — cláusulas-padrão da Res. CD/ANPD nº 19/2024 (D5 resolvido).

## A007 — Direitos do titular (DSAR)

- **Finalidade**: atender acesso, correção, exclusão e portabilidade.
- **Dados**: os das demais atividades + histórico de atendimento.
- **Sensíveis?** Não.
- **Base legal**: Art. 7º, II — cumprimento de obrigação legal (Art. 18).
- **Prazo ATPP**: simplificado em até 15 dias; completo em até 30 dias (Art. 14 da Res. 2/2022).

## A008 — Correção de nome e e-mail

- **Finalidade**: manter cadastro correto.
- **Dados**: nome, e-mail.
- **Base legal**: Art. 7º, II (Art. 18, III) combinada com Art. 7º, V.
- **Gap**: hoje o nome muda só local; PR-10 propaga ao `user_metadata`.

## A009 — Preferências e estado do app

- **Finalidade**: lembrar tema, modo, onboarding e configuração WebDAV.
- **Dados**: preferências; credenciais WebDAV no cofre.
- **Base legal**: Art. 7º, V — execução de contrato.
- **Nota**: servidor WebDAV é escolhido pelo titular e atua como controlador independente do próprio servidor.

## A010 — Registro de acesso sensível

- **Finalidade**: rastrear acesso a dados sensíveis e apoiar resposta a incidente.
- **Dados**: evento, ator, alvo, timestamp; sem payload de compra.
- **Base legal**: Art. 7º, IX — legítimo interesse em segurança da informação (Art. 46).
- **LIA**: [`.lgpd/lia/a010-auditoria.md`](lia/a010-auditoria.md).

## Avaliação do melhor interesse (Art. 14 + Enunciado CD/ANPD nº 1/2023)

O app é público e não tem aferição de idade, então adolescentes de 12 a 17 anos podem usá-lo. O tratamento se apoia em execução de contrato (Art. 7º, V) e, para analytics, consentimento (Art. 7º, I).

- **Benefício**: controle de gastos pessoais, sem custo e sem publicidade.
- **Minimização**: sem localização, contatos, microfone, identificador de publicidade, perfil comportamental ou decisão automatizada sobre o menor.
- **Risco residual**: inferência de saúde a partir de itens; mitigada por agregação, opt-in e ausência de venda de dados.
- **Conclusão**: não há tratamento que contrarie o melhor interesse; a aferição de idade e o ECA Digital são avaliados em L7.

## Pendências

- Validação jurídica de todas as bases (D3).
- LIA de A010 e, se D3 mudar, LIA de A005.
- Assinatura efetiva do DPA e das SCCs com Supabase e GitHub (mecanismo definido: Res. 19/2024).
- Reavaliação sempre que a finalidade mudar (Art. 9º, § 2º).
