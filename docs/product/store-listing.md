# Texto de loja e respostas de segurança de dados

Base para Google Play, F-Droid e release do GitHub. Toda promessa precisa caber
em `NfceCoverage`; nada de "todos os estados".

## Identidade

| Campo | Valor |
| --- | --- |
| Nome do app | MeuGasto |
| Nome completo | MeuGasto — gastos de supermercado por NFC-e |
| Categoria | Finanças |
| Classificação | Livre (sem anúncios, sem compras no app) |
| E-mail de suporte | lnbash93@gmail.com |
| Política de privacidade | https://bashln.github.io/MeuGasto/privacidade.html |
| Código-fonte | https://github.com/bashln/MeuGasto |
| Licença | GNU AGPLv3 |

## Descrição curta (80 caracteres)

> Escaneie o QR Code da nota e acompanhe seus gastos sem digitar nada.

## Descrição completa

> **Seus gastos de supermercado, sem digitar uma linha.**
>
> Escaneie o QR Code da NFC-e e o MeuGasto registra estabelecimento, data, itens,
> quantidades e preços automaticamente.
>
> **Privacidade por padrão**
> No modo local, tudo fica no seu aparelho. Sem conta obrigatória, sem anúncios e
> sem venda de dados. A chave da nota é guardada apenas como hash.
>
> **Cobertura por estado**
> Cada estado tem o próprio portal de nota fiscal. A leitura automática funciona
> em alguns estados e está em teste em outros. Antes de contar com ela, veja a
> tela "Cobertura da NFC-e" em Ajustes — o app avisa quando o seu estado ainda não
> é suportado.
>
> **Relatórios que ajudam a decidir**
> Total por período, evolução mês a mês, gasto por estabelecimento, produtos mais
> comprados, histórico de preço e comparador por unidade (kg, g, L, ml, un).
>
> **Nuvem opcional**
> Se quiser usar em mais de um aparelho, ative o modo nuvem. Os dados são
> isolados por conta e protegidos por Row Level Security.
>
> **Software livre**
> Código aberto sob GNU AGPLv3. Audite, compile e contribua.
>
> O MeuGasto não substitui o cupom fiscal como comprovante e não tem vínculo com
> a SEFAZ.

## O que há de novo (primeira versão pública)

> Primeira versão divulgada ao público. Leitura multiestado com confirmação no
> navegador quando o portal exige, tela de cobertura por estado e canal de
> suporte no app.

## Segurança dos dados (formulário do Play)

| Pergunta | Resposta |
| --- | --- |
| O app coleta ou compartilha dados? | Sim, apenas se o usuário ativar o modo nuvem. |
| Dados coletados | E-mail e identificador da conta; compras, itens e listas. |
| Finalidade | Funcionalidade do app (sincronização e backup). |
| Dados compartilhados com terceiros | Supabase (hospedagem) e GitHub (distribuição). Sem venda. |
| Criptografia em trânsito | Sim (HTTPS/TLS). |
| Exclusão de dados | Dentro do app (conta e dados) e por e-mail. |
| Dados de localização, contatos, mídia | Não. |
| Publicidade | Não. |

## Capturas de tela

1. Início com total do mês.
2. Leitura do QR Code.
3. Confirmação dos itens lidos.
4. Relatórios.
5. Cobertura da NFC-e.

## Checklist antes de publicar

- [ ] Conferir números e estados contra `NfceCoverage` no dia da publicação.
- [ ] Confirmar URL da política acessível sem login.
- [ ] Testar o e-mail de suporte antes de divulgar.
- [ ] Revisar texto para não prometer cobertura nacional.
- [ ] Publicar nota da versão com `versionName` correta.
