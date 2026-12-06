# ADR 0009: Frontend em Angular com TypeScript

|             |                                                                                           |
| ----------- | ----------------------------------------------------------------------------------------- |
| **Status**  | Aceita                                                                                    |
| **Data**    | 06/12/2026                                                                                |
| **Relação** | Substitui a escolha do frontend da ADR 0003 (React); o resto da ADR 0003 continua valendo |

## Contexto

A ADR 0003 escolheu React com TypeScript para o frontend. O backend ficou pronto antes, e nenhuma tela nem código do frontend foi escrito, então trocar agora não desperdiça trabalho. A API, o formato das respostas e a autenticação por sessão não dependem do framework.

Motivo da troca: (escreva aqui, com as suas palavras, por que você prefere o Angular)

## Decisão

O frontend será feito em **Angular com TypeScript**, usando o Angular CLI. O restante da ADR 0003 não muda: Java e Spring Boot, PostgreSQL, monólito.

## Alternativas consideradas

| Alternativa                                               | Por que não                                                                                                                                      |
| --------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| React com TypeScript (decisão anterior)                   | Funciona bem, mas exige escolher e combinar bibliotecas para rotas, formulários e requisições; a troca foi decidida por preferência pelo Angular |
| Páginas geradas pelo servidor (sem framework de frontend) | O produto precisa de telas interativas (revisão rápida de itens, gráficos)                                                                       |

## Consequências

**Positivas:**

- O Angular já traz rotas, formulários, cliente HTTP e testes, então há menos bibliotecas para escolher e manter.
- O cliente HTTP do Angular trata a proteção CSRF por padrão, com o mesmo cookie e cabeçalho do backend (XSRF-TOKEN e X-XSRF-TOKEN). A confirmar na primeira tela de login.
- Injeção de dependência e serviços tipados lembram a organização do backend em Spring, o que ajuda a manter o mesmo raciocínio nos dois lados.
- Em desenvolvimento, o servidor do Angular encaminha as chamadas para o backend (proxy), então navegador e API ficam na mesma origem e não é preciso configurar CORS.

**Negativas e cuidados:**

- Curva de aprendizado própria (templates, RxJS e signals) e mais estrutura inicial que o React.
- O frontend ainda precisa de decisões novas: biblioteca de componentes, forma de organizar o estado e o design das telas.

**Quando revisar:** se a produtividade no frontend ficar claramente pior que a esperada depois das primeiras telas.
