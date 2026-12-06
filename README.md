# Controle de Compras de Mercado

[![CI](https://github.com/GustavoInTech/controle-compras-mercado/actions/workflows/ci.yml/badge.svg)](https://github.com/GustavoInTech/controle-compras-mercado/actions/workflows/ci.yml)

Aplicação web para acompanhar quanto você gasta no supermercado, a partir do texto das suas notas fiscais (NFC-e). Você cola o texto da nota, o sistema lê e organiza os itens, e mostra o gasto do mês, o gasto por categoria, onde cada produto é mais barato e o que ficou mais caro.

Projeto pessoal, feito para uso de família e amigos, e para estudar engenharia de software de ponta a ponta: requisitos, arquitetura, decisões registradas, banco versionado, testes e segurança.

## Estado do projeto

| Parte                                             | Situação           |
| ------------------------------------------------- | ------------------ |
| Backend (API em Java e Spring Boot)               | Completo e testado |
| Banco de dados (PostgreSQL, migrações com Flyway) | Completo           |
| Frontend (Angular e TypeScript)                   | Ainda não iniciado |

## O que o backend já faz

- **Cadastro e login** com sessão em cookie, proteção contra CSRF e exclusão da conta com todos os dados.
- **Leitura da nota:** o texto copiado da página da NFC-e vira mercado, itens e totais, com conferência das contas (a soma dos itens precisa bater com o total). Mostra uma prévia antes de gravar.
- **Nota repetida é recusada**, mesmo que venha de outra versão da página (computador ou celular).
- **Produtos e categorias:** o sistema sugere o produto, a categoria e o conteúdo da embalagem de cada item novo, e aprende o que você confirma, sem inteligência artificial.
- **Dashboard do mês:** gasto pago, gasto por categoria, comparação com o mês anterior e progresso da meta mensal.
- **Preços:** preço por kg, por litro ou por unidade, histórico, onde cada produto é mais barato e o que ficou mais caro.

## Como funciona (resumo)

A Fazenda não permite que o sistema leia a nota automaticamente, então a entrada é **por texto copiado** ([ADR 0001](docs/decisoes/0001-nao-ler-site-da-fazenda.md) e [0002](docs/decisoes/0002-entrada-por-copiar-e-colar.md)). O texto não é guardado: só os dados organizados (mercado, itens, valores). O CPF que aparece na nota é ignorado.

## Tecnologias

Java 21, Spring Boot 4.0, Spring Security, Spring Data JPA, PostgreSQL 17, Flyway, Maven, Docker (só para o banco). Testes com JUnit e Spring Test. O frontend será em Angular com TypeScript.

## Como rodar

### O que você precisa ter instalado

- Java 21 (JDK)
- Docker Desktop (para o banco de dados)
- Git
- Node.js (só para o teste de ponta a ponta)

### 1. Baixar o projeto

```
git clone https://github.com/GustavoInTech/controle-compras-mercado.git
cd controle-compras-mercado\backend
```

### 2. Configurar a senha do banco

Crie o arquivo `.env` a partir do modelo e troque a senha por uma sua (serve só no seu computador; evite espaços, aspas e o símbolo `$`):

```
copy .env.example .env
```

O arquivo `.env` fica de fora do Git, de propósito. No Linux ou no macOS, use `cp .env.example .env`.

### 3. Ligar o banco

Com o Docker Desktop aberto:

```
docker compose up -d
docker compose ps
```

Espere o banco aparecer como `healthy`. Ele usa a porta 5433 do seu computador.

### 4. Ligar o servidor

```
mvnw spring-boot:run
```

(No Linux e no macOS: `./mvnw spring-boot:run`.) Na primeira vez ele baixa as dependências e as tabelas são criadas automaticamente pelo Flyway. Quando aparecer `Started ComprasApplication`, confira num navegador ou com o `curl`:

```
curl http://localhost:8080/api/saude
```

### Para desligar

`Ctrl+C` no terminal do servidor e `docker compose down` para o banco (os dados ficam guardados). `docker compose down -v` apaga também os dados.

## Testes

Com o banco ligado, na pasta `backend`:

```
mvnw test
```

São mais de 150 testes automatizados. Os do leitor da nota, do identificador, das sugestões e dos preços são em Java puro e usam notas reais anonimizadas (`backend/src/test/resources/notas`). Os demais sobem o Spring com o banco de verdade e conferem, entre outras coisas, que um usuário nunca enxerga os dados de outro.

### Teste de ponta a ponta

Com o servidor rodando (passo 4), na raiz do repositório:

```
node scripts\teste-ponta-a-ponta.mjs
```

Ele usa o servidor de verdade: cadastra dois usuários, registra notas, revisa produtos, confere o dashboard e os preços, verifica o isolamento entre usuários e exclui as contas no fim.

## Estrutura do repositório

```
controle-compras-mercado/
├── README.md
├── docs/                    requisitos, arquitetura, modelo de dados, segurança e decisões
│   └── decisoes/            os ADRs (registros de decisão)
├── scripts/                 teste de ponta a ponta
└── backend/
    ├── docker-compose.yml   o banco de dados
    ├── .env.example         modelo das variáveis (a senha do banco)
    └── src/
        ├── main/java/...    o código, organizado por funcionalidade
        ├── main/resources/db/migration/   as migrações do banco (Flyway)
        └── test/            os testes e as notas de exemplo
```

## Documentação

- [Requisitos](docs/01-requisitos.md)
- [Arquitetura](docs/02-arquitetura.md)
- [Modelo de dados](docs/03-modelo-de-dados.md)
- [Revisão de segurança](docs/04-revisao-de-seguranca.md)

Decisões de projeto registradas:

- [0001: Não ler automaticamente o site da Fazenda](docs/decisoes/0001-nao-ler-site-da-fazenda.md)
- [0002: Entrada de notas por texto copiado](docs/decisoes/0002-entrada-por-copiar-e-colar.md)
- [0003: Java, Spring Boot, PostgreSQL e Angular](docs/decisoes/0003-stack-java-spring-boot.md)
- [0004: Autenticação por sessão com cookie](docs/decisoes/0004-autenticacao-por-sessao-com-cookie.md)
- [0005: Produtos e associação de nomes](docs/decisoes/0005-produtos-e-associacao-de-nomes.md)
- [0006: Preços por unidade de medida](docs/decisoes/0006-precos-por-unidade-de-medida.md)
- [0007: Reconhecer a nota duplicada em todos os caminhos](docs/decisoes/0007-reconhecer-nota-duplicada-em-todos-os-caminhos.md)

## Privacidade

O texto bruto da nota e o CPF nunca são gravados nem aparecem em logs. Cada usuário só enxerga os próprios dados, e excluir a conta apaga tudo. Mais detalhes na [revisão de segurança](docs/04-revisao-de-seguranca.md).

## Próximos passos

Frontend em Angular (design e telas) e hospedagem.

## Autor

Gustavo ([GustavoInTech](https://github.com/GustavoInTech))
