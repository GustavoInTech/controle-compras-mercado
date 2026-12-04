# Revisão de segurança

|            |                                                                                                             |
| ---------- | ----------------------------------------------------------------------------------------------------------- |
| **Data**   | 03/12/2026                                                                                                  |
| **Escopo** | Backend (autenticação, autorização, entrada de dados, privacidade). Frontend e hospedagem ainda não existem |
| **Método** | Leitura do código e testes automatizados; o leitor de notas foi medido com entradas hostis                  |

## Resultado

| Área           | Item                                                                            | Situação                                                       |
| -------------- | ------------------------------------------------------------------------------- | -------------------------------------------------------------- |
| Autenticação   | Senha com hash BCrypt, nunca em texto puro                                      | Ok                                                             |
|                | Mesma mensagem de erro para e-mail inexistente e senha errada                   | Ok                                                             |
|                | Troca do identificador da sessão no login (contra fixação de sessão)            | Ok                                                             |
|                | Senha limitada a 72 bytes (o que o BCrypt considera)                            | Corrigido e testado                                            |
|                | Limite de tentativas de login                                                   | **Pendente antes de abrir ao público**                         |
| Sessão e CSRF  | Cookie `HttpOnly` e `SameSite=Lax`                                              | Ok                                                             |
|                | Proteção CSRF por cookie e cabeçalho, conferida no servidor real com `curl`     | Ok                                                             |
|                | Cookie `Secure` e HTTPS                                                         | **Pendente no deploy**                                         |
| Autorização    | Toda rota exige login, exceto saúde, cadastro e login                           | Ok, com teste que descobre as rotas sozinho                    |
|                | Toda consulta filtra pelo usuário logado; recurso de outro usuário responde 404 | Ok, com teste de isolamento por endpoint                       |
|                | Lojas compartilhadas só podem ser usadas por quem tem nota nelas                | Corrigido e testado                                            |
| Entrada        | Validação de tamanhos e formatos em todos os pedidos                            | Ok                                                             |
|                | Leitor de notas sem tempo explosivo com texto hostil (ReDoS)                    | Corrigido e testado                                            |
|                | Tamanho máximo do corpo do pedido                                               | **Pendente no deploy** (servidor na frente)                    |
|                | Consultas ao banco com parâmetros, sem concatenar texto                         | Ok (conferir com `git grep -n "@Query" backend/src/main`)      |
| Privacidade    | Texto bruto da nota e CPF nunca gravados                                        | Ok                                                             |
|                | Erros de validação não registram o valor recusado; SQL não aparece no log       | Ok                                                             |
|                | Exclusão de conta apaga os dados e exige a senha                                | Ok                                                             |
|                | Segredos fora do Git (`.env`)                                                   | Ok (conferir com `git log --all -- backend/.env`)              |
| Infraestrutura | Dependências monitoradas pelo Dependabot                                        | Configurado; varredura de vulnerabilidades ainda não executada |
|                | Cabeçalhos de segurança padrão do Spring                                        | Ok; política de conteúdo (CSP) fica para o frontend            |
|                | Integração contínua                                                             | Pendente                                                       |

## Limitações aceitas

- O cadastro avisa quando o e-mail já existe (409). É o preço de um cadastro simples para um grupo pequeno; o login não revela nada.
- Duas contas da mesma casa não enxergam as notas uma da outra (decisão de privacidade).

## Antes de abrir ao público

1. Limitar as tentativas de login por e-mail e por endereço.
2. Cookie `Secure`, HTTPS e HSTS.
3. Limite do tamanho do corpo do pedido e tempo máximo de resposta no servidor de entrada.
4. Revisar de novo, incluindo o frontend (política de conteúdo, armazenamento no navegador).
