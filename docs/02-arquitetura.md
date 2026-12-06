# Arquitetura: Controle de Compras de Mercado

|                |                                                         |
| -------------- | ------------------------------------------------------- |
| **Versão**     | 1.0                                                     |
| **Data**       | 03/12/2026                                              |
| **Autor**      | Gustavo                                                 |
| **Baseado em** | [Requisitos](01-requisitos.md)                          |
| **Estado**     | Backend completo e testado; frontend ainda não iniciado |

---

## 1. Visão geral

O sistema é um **monólito**: um único backend que concentra toda a lógica, um frontend e um banco de dados. Para um projeto desenvolvido por uma pessoa e usado por poucos usuários, isso é o mais simples de construir, testar e colocar no ar. Dividir em microsserviços só traria complexidade sem benefício.

```mermaid
flowchart LR
    U["Usuário (celular ou computador)"] --> F["Frontend: Angular + TypeScript"]
    F -->|"HTTPS, JSON, cookie de sessão"| B["Backend: Java + Spring Boot"]
    B --> D[("PostgreSQL")]
```

## 2. Peças e responsabilidades

| Peça                   | Tecnologia                          | Responsabilidade                                                                         |
| ---------------------- | ----------------------------------- | ---------------------------------------------------------------------------------------- |
| Frontend (a construir) | Angular + TypeScript (Angular CLI)  | Telas, formulários, gráficos. Não contém regra de negócio nem conta de dinheiro          |
| Backend                | Java 21, Spring Boot 4.0, Maven     | Autenticação, leitura e validação da nota, regras de negócio, consultas de gasto e preço |
| Banco de dados         | PostgreSQL 17, migrações com Flyway | Guardar usuários, notas, itens, produtos e mercados                                      |

Regra de ouro: **o frontend só mostra e coleta; quem decide, valida e calcula é o backend.** Tudo o que importa (soma da nota, nota duplicada, dados de cada usuário, porcentagens e variações) é verificado e calculado no servidor, porque o navegador pode ser manipulado.

## 3. Organização do backend

O código é organizado **por funcionalidade**, e não por tipo de arquivo. Cada pasta cuida de um assunto:

```
backend/src/main/java/com/gustavointech/compras/
├── usuario/     cadastro, login, sessão, meta mensal, exclusão da conta, segurança
├── nota/        prévia, salvar, listar, excluir; reconhecimento de nota duplicada
├── leitor/      leitor do texto da NFC-e (Java puro, sem Spring)
├── mercado/     lojas, identificadas pelo CNPJ
├── produto/     produtos, categorias, apelidos, itens para revisar, sugestões
├── preco/       preço por kg, litro ou unidade; histórico, comparação entre lojas, "ficou mais caro"
├── relatorio/   dashboard do mês: gasto, por categoria, comparação e meta
└── saude/       verificação de que o sistema está no ar
```

Dentro de cada pasta, o padrão é `controller` (recebe a requisição) → `service` (regra de negócio) → `repository` (acesso ao banco).

**As contas delicadas ficam em Java puro, sem Spring**, para serem testadas sem banco e com notas reais (RNF08): o leitor da nota (`leitor/`), o identificador da nota, o leitor de conteúdo da embalagem, o dicionário de categorias, a calculadora de preços e a análise de preços. O leitor é a parte mais frágil do sistema, porque depende do formato do texto da SEFAZ; isolado, é fácil de testar e de trocar se o formato mudar.

## 4. Fluxo principal: registrar uma nota

```mermaid
sequenceDiagram
    actor U as Usuário
    participant F as Frontend
    participant B as Backend
    participant L as Leitor de nota
    participant D as PostgreSQL
    U->>F: Cola o texto da nota
    F->>B: POST /api/notas/previa (texto, link opcional)
    B->>L: ler(texto)
    L-->>B: dados organizados + avisos
    B->>D: algum código desta nota já existe para este usuário?
    D-->>B: não
    B-->>F: prévia (mercado, itens, total, avisos, jaRegistrada)
    U->>F: Confere e confirma (informa a data, se faltar)
    F->>B: POST /api/notas (texto + data)
    B->>L: ler(texto) de novo e validar
    B->>D: grava mercado, nota e itens (uma transação), ligando os nomes já conhecidos
    B-->>F: 201 (resumo da nota)
    F->>B: GET /api/produtos/pendentes
    B-->>F: nomes para revisar, com sugestões
```

Decisões de projeto desse fluxo:

1. **A prévia não grava nada.** Só lê, valida e mostra ao usuário. Se ele desistir, nada fica no banco.
2. **Ao confirmar, o frontend reenvia o texto e o backend lê de novo.** O backend não confia nos dados que voltam do navegador e não precisa guardar estado entre a prévia e a confirmação.
3. **O texto bruto nunca é gravado**, nem em banco nem em log (ele pode conter CPF). Quando um pedido é recusado por validação, a resposta lista só os nomes dos campos, nunca o valor recusado.
4. **A gravação é uma transação única:** ou grava mercado, nota e todos os itens, ou não grava nada.
5. **Nota repetida é recusada com 409** (ver seção 6). Nota que não confere (soma, CNPJ, data, tamanhos) é recusada com 422 e a lista de motivos.
6. **Produto e categoria vêm depois de salvar.** A nota é registrada na hora; os itens cujo nome o usuário já confirmou naquela loja são ligados sozinhos, e os demais entram numa lista "para revisar". Enquanto não revisados, aparecem como "Sem categoria" no dashboard. Isso evita travar o usuário num formulário (RNF01).

## 5. Como o sistema reconhece o mesmo produto (RF12)

O nome do produto muda de mercado para mercado ("ARROZ TIO JOAO T1 5KG" e "ARROZ TIO JOAO TIPO 1 5 KG"), e o código do item é interno de cada loja (RN05). Sem usar IA, o reconhecimento funciona em camadas ([ADR 0005](decisoes/0005-produtos-e-associacao-de-nomes.md)):

1. **Nome normalizado** (maiúsculas, sem acento nem pontuação).
2. **Apelido já conhecido:** a unidade de decisão é o apelido (usuário, loja e nome normalizado). Se aquele nome já foi associado a um produto naquela loja, o item é ligado automaticamente ao salvar a nota.
3. **Sugestões, que nunca são aplicadas sozinhas:**
   - _Produto parecido:_ similaridade de texto no PostgreSQL (`pg_trgm`, limite de 0,4) entre o nome novo e os nomes que o usuário já confirmou. O mesmo nome exato em outra loja é sugestão de confiança ALTA; um nome só parecido, MÉDIA.
   - _Categoria:_ o mesmo nome já confirmado em outra loja; senão, um dicionário de palavras (testado com notas reais); sem pista, "Outros".
   - _Conteúdo da embalagem:_ leitura de "1kg", "672G", "200ML", "C/20" no nome original da nota.
4. **Confirmação do usuário:** com um toque ele aceita a sugestão, corrige ou cria um produto novo. O sistema **lembra** (RN08) e liga retroativamente todos os itens do usuário com aquele nome naquela loja, em todas as notas. Corrigir uma ligação errada é associar o mesmo nome a outro produto.

Produtos e apelidos pertencem a **cada usuário**. É mais simples e protege a privacidade. Um catálogo compartilhado fica para uma versão futura.

## 6. Como a nota repetida é reconhecida (RN06)

A mesma compra pode ser copiada de duas versões da página da nota: a do computador traz a chave de 44 dígitos e a data; a do celular, sem "Informações gerais", não traz nenhuma das duas ([ADR 0007](decisoes/0007-reconhecer-nota-duplicada-em-todos-os-caminhos.md)). Cada nota guarda até três códigos, cada um único por usuário:

| Código              | De onde vem                                                                                        |
| ------------------- | -------------------------------------------------------------------------------------------------- |
| `chave_acesso`      | Os 44 dígitos (do texto ou do link do QR Code)                                                     |
| `numero_nota`       | CNPJ, série e número sem zeros à esquerda; vem da chave, ou das linhas "Número" e "Série" do texto |
| `impressao_digital` | Resumo (SHA-256) do mercado, data, total e itens; sempre guardado ao salvar                        |

Basta **um** código coincidir com uma nota do mesmo usuário para a nota ser considerada repetida, em qualquer ordem das versões. Dois usuários diferentes podem registrar a mesma compra.

## 7. Como os preços são comparados (RF13 a RF15)

Detalhes na [ADR 0006](decisoes/0006-precos-por-unidade-de-medida.md).

- Todo preço é convertido para a unidade da sua **família**: por kg (peso), por litro (volume), por unidade (por exemplo, um ovo) ou por embalagem (quando o conteúdo não foi informado). Só se compara preço dentro da mesma família; as compras de outra família ficam de fora e são contadas na resposta.
- O **conteúdo da embalagem é do nome numa loja** (do apelido), e não do produto: duas lojas vendem tamanhos diferentes do mesmo produto.
- O **preço de uma compra** é o menor preço por unidade pago pelo produto naquela loja e naquela nota.
- **"Onde é mais barato":** o último preço de cada loja, com a data. Mais de 90 dias aparece como "desatualizado".
- **"Ficou mais caro":** a última compra numa loja contra a anterior **na mesma loja**.
- O preço usado é o de prateleira impresso na nota. O desconto da nota é geral (RN11) e não é rateado entre os itens.

## 8. API

Todas as rotas exigem login, exceto as marcadas como públicas. Rotas que alteram dados (POST, PUT, DELETE) exigem também o cabeçalho `X-XSRF-TOKEN`, com o valor do cookie `XSRF-TOKEN`.

| Método e rota                                          | O que faz                                                                             |
| ------------------------------------------------------ | ------------------------------------------------------------------------------------- |
| `GET /api/saude` (pública)                             | Verifica se o sistema está no ar                                                      |
| `POST /api/auth/cadastro` (pública)                    | Cria a conta (409 se o e-mail já existe)                                              |
| `POST /api/auth/login` (pública)                       | Entra e cria a sessão (401 com mensagem única para e-mail inexistente e senha errada) |
| `GET /api/auth/eu`                                     | Quem está logado                                                                      |
| `POST /api/auth/logout`                                | Sai                                                                                   |
| `POST /api/notas/previa`                               | Lê o texto e devolve a prévia, sem gravar                                             |
| `POST /api/notas`                                      | Confirma e grava a nota (201; 409 repetida; 422 não confere)                          |
| `GET /api/notas?ano=&mes=`                             | Histórico do mês (padrão: mês atual)                                                  |
| `GET /api/notas/{id}`                                  | Detalhe de uma nota, com os itens                                                     |
| `DELETE /api/notas/{id}`                               | Exclui uma nota                                                                       |
| `GET /api/categorias`                                  | Lista fixa de categorias                                                              |
| `GET /api/produtos`                                    | Produtos do usuário                                                                   |
| `GET /api/produtos/pendentes`                          | Nomes "para revisar", com sugestões de produto, categoria e conteúdo                  |
| `POST /api/produtos`                                   | Cria um produto; opcionalmente já liga um nome (e o conteúdo)                         |
| `PUT /api/produtos/{id}` / `DELETE /api/produtos/{id}` | Edita nome e categoria; exclui (os itens voltam a "para revisar")                     |
| `GET /api/produtos/{id}/apelidos`                      | Nomes (por loja) ligados ao produto, com o conteúdo da embalagem                      |
| `POST /api/produtos/{id}/apelidos`                     | Liga um nome a um produto em todas as notas; também corrige uma ligação e o conteúdo  |
| `GET /api/produtos/{id}/precos?referencia=`            | Histórico de preços e comparação entre lojas                                          |
| `GET /api/produtos/variacoes`                          | Produtos que mudaram de preço, por loja                                               |
| `GET /api/relatorios/mes?ano=&mes=`                    | Dashboard do mês: gasto, por categoria, comparação com o mês anterior, meta           |
| `GET`, `PUT`, `DELETE /api/usuario/meta`               | Consulta, define e remove a meta mensal                                               |
| `POST /api/usuario/excluir`                            | Exclui a conta e todos os dados, pedindo a senha (LGPD)                               |

Respostas de erro comuns: 400 (pedido inválido), 401 (sem login), 403 (token CSRF ausente, ou senha incorreta ao excluir a conta), 404 (não existe **ou é de outro usuário**), 409 (repetido), 422 (o pedido está bem escrito, mas não pode ser aceito), 429 (muitas tentativas de login; o cabeçalho `Retry-After` diz quantos segundos esperar).

## 9. Segurança e privacidade

- **Sessão com cookie** `HttpOnly` e `SameSite=Lax`, com proteção CSRF por cookie e cabeçalho ([ADR 0004](decisoes/0004-autenticacao-por-sessao-com-cookie.md)).
- Senha guardada com hash (BCrypt), nunca em texto puro. Mesma mensagem para e-mail inexistente e senha errada, para não revelar quais e-mails têm conta.
- **Toda consulta ao banco filtra pelo usuário logado.** O banco não faz isso sozinho, então é responsabilidade do código, e cada endpoint tem teste automatizado que garante que um usuário não vê nem altera dados de outro. O recurso de outro usuário responde 404 (e não 403), para não revelar que ele existe.
- O CPF que vem no texto é ignorado pelo leitor e não aparece em nenhum resultado.
- O texto da nota não vai para logs, e erros de validação não registram o valor recusado.
- Entradas limitadas: tamanho do texto da nota, tamanho e valor de cada item (422 com os motivos).
- Excluir a conta pede a senha, apaga todos os dados do usuário em cascata e encerra a sessão (RF18).
- Segredos (senha do banco) em variáveis de ambiente (`.env`), fora do repositório. HTTPS em produção.

## 10. Como a arquitetura atende os requisitos principais

| Requisito                     | Como é atendido                                                                                                  |
| ----------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| RNF01 (rápido, sem digitação) | Prévia imediata; nomes já conhecidos são ligados sozinhos; o resto é revisado depois, com sugestões de um toque  |
| RNF03 (precisão em dinheiro)  | `BigDecimal` no Java, `NUMERIC` no banco, nunca `double`; contas no backend                                      |
| RNF04 (privacidade)           | Texto bruto e CPF não são gravados; dados isolados por usuário; exclusão de conta                                |
| RNF08 (manutenção)            | Contas delicadas em Java puro, testadas com notas reais anonimizadas                                             |
| RNF09 (confiabilidade)        | Validações da nota (RN02) antes de gravar; erro claro e lista de motivos; trava de nota repetida também no banco |
| RNF07 (custo)                 | Monólito simples, uma única aplicação para hospedar; sem IA                                                      |

## 11. Testes e ambientes

- **Testes:** Java puro sem Spring (leitor, identificador da nota, leitor de conteúdo, dicionário, cálculo e análise de preços) e testes de integração com Spring e PostgreSQL real, em que cada teste desfaz o que gravou. Rodam com `mvnw test`.
- **Desenvolvimento:** PostgreSQL em Docker (Docker Compose, porta 5433), backend e frontend rodando na máquina.
- **Migrações:** Flyway, com os scripts versionados no repositório (ver o [modelo de dados](03-modelo-de-dados.md)).
- **Integração contínua:** GitHub Actions roda os testes e o teste de ponta a ponta a cada push na main.
- **Produção:** a definir.

## 12. Decisões ainda abertas

1. Onde hospedar backend e banco. Hospedagem gratuita para Java é mais limitada, e os planos atuais precisam ser conferidos antes de decidir (risco R6).
2. Biblioteca de componentes e identidade visual do frontend.
3. Atualização para Java 25, como tarefa à parte.
4. Configurar a integração contínua (GitHub Actions rodando os testes a cada push).

## 13. Decisões já registradas

- [0001: Não ler automaticamente o site da Fazenda](decisoes/0001-nao-ler-site-da-fazenda.md)
- [0002: Entrada de notas por texto copiado](decisoes/0002-entrada-por-copiar-e-colar.md)
- [0003: Java, Spring Boot, PostgreSQL e Angular](decisoes/0003-stack-java-spring-boot.md)
- [0004: Autenticação por sessão com cookie](decisoes/0004-autenticacao-por-sessao-com-cookie.md)
- [0005: Produtos e associação de nomes](decisoes/0005-produtos-e-associacao-de-nomes.md)
- [0006: Preços por unidade de medida](decisoes/0006-precos-por-unidade-de-medida.md)
- [0007: Reconhecer a nota duplicada em todos os caminhos](decisoes/0007-reconhecer-nota-duplicada-em-todos-os-caminhos.md)

Modelo de dados: [03-modelo-de-dados.md](03-modelo-de-dados.md)
