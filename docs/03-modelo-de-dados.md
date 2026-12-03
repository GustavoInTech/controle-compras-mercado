# Modelo de Dados: Controle de Compras de Mercado

|                |                                                                   |
| -------------- | ----------------------------------------------------------------- |
| **Versão**     | 1.0                                                               |
| **Data**       | 03/12/2026                                                        |
| **Banco**      | PostgreSQL 17                                                     |
| **Baseado em** | [Requisitos](01-requisitos.md) e [Arquitetura](02-arquitetura.md) |

---

## 1. Diagrama

```mermaid
erDiagram
    USUARIO ||--o{ NOTA : registra
    USUARIO ||--o{ PRODUTO : possui
    MERCADO ||--o{ NOTA : emite
    NOTA ||--|{ ITEM_NOTA : contem
    PRODUTO ||--o{ ITEM_NOTA : agrupa
    CATEGORIA ||--o{ PRODUTO : classifica
    PRODUTO ||--o{ PRODUTO_APELIDO : tem
    MERCADO ||--o{ PRODUTO_APELIDO : usa

    USUARIO {
        bigint id PK
        varchar email UK
        varchar senha_hash
        numeric meta_mensal
        timestamp criado_em
    }
    MERCADO {
        bigint id PK
        varchar cnpj UK
        varchar nome
        varchar endereco
    }
    NOTA {
        bigint id PK
        bigint usuario_id FK
        bigint mercado_id FK
        varchar identificador
        varchar chave_acesso
        varchar numero_nota
        varchar impressao_digital
        date data_compra
        numeric valor_total
        numeric desconto
        numeric valor_a_pagar
        timestamp criado_em
    }
    ITEM_NOTA {
        bigint id PK
        bigint nota_id FK
        bigint produto_id FK
        varchar nome_original
        varchar nome_normalizado
        varchar codigo_mercado
        numeric quantidade
        varchar unidade
        numeric preco_unitario
        numeric total
    }
    PRODUTO {
        bigint id PK
        bigint usuario_id FK
        bigint categoria_id FK
        varchar nome
        timestamp criado_em
    }
    PRODUTO_APELIDO {
        bigint id PK
        bigint usuario_id FK
        bigint mercado_id FK
        bigint produto_id FK
        varchar nome_normalizado
        numeric conteudo_quantidade
        varchar conteudo_unidade
    }
    CATEGORIA {
        bigint id PK
        varchar nome UK
    }
```

## 2. Tabelas

| Tabela            | Para que serve                                                                                                                                    |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| `usuario`         | Quem tem conta. Guarda também a meta mensal (opcional, um único valor). O e-mail é único sem diferenciar maiúsculas de minúsculas                 |
| `mercado`         | Uma loja, identificada pelo CNPJ completo (RN07). Dado público, compartilhado entre usuários                                                      |
| `nota`            | Uma compra. Pertence a um usuário e a um mercado                                                                                                  |
| `item_nota`       | Cada linha da nota, com o nome exatamente como veio e o nome normalizado                                                                          |
| `produto`         | Produto "de verdade" do usuário, que agrupa itens de nomes diferentes (RF12)                                                                      |
| `produto_apelido` | Memória do sistema: "nesta loja, este nome normalizado é este produto" (RN08), com o conteúdo da embalagem desse nome                             |
| `categoria`       | Lista fixa de categorias, criada por migração (Hortifruti, Carnes, Laticínios, Bebidas, Padaria, Mercearia, Congelados, Limpeza, Higiene, Outros) |

## 3. Regras e restrições

**Dinheiro e quantidades**

- Valores monetários em `NUMERIC` (nunca `FLOAT` ou `DOUBLE`); no Java, `BigDecimal` (RNF03).
- Quantidade com 3 casas decimais, porque a nota traz pesos como 0,245 kg. O preço unitário tem 4 casas.
- `item_nota.total` guarda o valor impresso na nota, sem recalcular (RN01).

**Identidade da nota (RN06 e [ADR 0007](decisoes/0007-reconhecer-nota-duplicada-em-todos-os-caminhos.md))**

- Cada nota guarda até três códigos, cada um **único por usuário** onde existe (índices únicos parciais):
  - `chave_acesso`: os 44 dígitos;
  - `numero_nota`: `CNPJ|série|número`, sem zeros à esquerda, vindo da chave ou das linhas "Número" e "Série";
  - `impressao_digital`: SHA-256 de `CNPJ|data|valor a pagar|código:nome:quantidade:total` de cada item.
- A coluna `identificador` continua obrigatória e única por usuário, e guarda o código principal: a chave, senão o número da nota, senão a impressão digital.
- A unicidade é por usuário para que duas pessoas da mesma casa possam registrar a mesma compra, cada uma na sua conta. Evitar a contagem dupla dentro de uma família não é objetivo da v1.
- A conta da impressão digital existe no Java (`IdentificadorNota`) e, repetida, na migração V5. As duas devem continuar iguais; mudar uma exige recalcular as notas guardadas.

**Produtos, apelidos e conteúdo da embalagem ([ADR 0005](decisoes/0005-produtos-e-associacao-de-nomes.md) e [0006](decisoes/0006-precos-por-unidade-de-medida.md))**

- `item_nota.produto_id` é **opcional**: o item é salvo antes de ser ligado a um produto. Sem produto, o item está "para revisar".
- `produto.categoria_id` também é opcional; sem ela, o item aparece como "Sem categoria".
- `produto_apelido` tem `UNIQUE (usuario_id, mercado_id, nome_normalizado)`.
- O conteúdo da embalagem (`conteudo_quantidade` e `conteudo_unidade`) é do **apelido**, e não do produto. Os dois campos vão juntos ou nenhum, e a unidade é uma de `G`, `KG`, `ML`, `L`, `UN` (restrição no banco).

**Privacidade (RNF04)**

- Não existe coluna para o texto bruto da nota nem para o CPF do consumidor.
- `produto` e `produto_apelido` têm `usuario_id`: cada usuário só enxerga os seus.
- Nenhuma consulta pode ser feita sem filtrar por `usuario_id` (nas tabelas que têm essa coluna, ou pela ligação com `nota`).

**Exclusões em cascata**

- Excluir um usuário apaga suas notas, itens, produtos e apelidos (RF18).
- Excluir uma nota apaga seus itens.
- Excluir um produto apaga seus apelidos e **deixa os itens sem produto** (voltam a "para revisar"); os itens não são apagados.

**Índices**

- `nota (usuario_id, data_compra)`: gasto do mês e histórico.
- `item_nota (nota_id)` e `item_nota (produto_id)`: itens de uma nota e histórico de preço de um produto.
- `produto (usuario_id)`.
- `produto_apelido (nome_normalizado)` com índice GIN de similaridade (`pg_trgm`): sugestões de produtos parecidos.
- Índices únicos parciais em `nota` por usuário e código (chave, número da nota, impressão digital).

## 4. Migrações (Flyway)

Os scripts ficam em `backend/src/main/resources/db/migration`. Um script que já rodou nunca é editado: toda mudança é um script novo.

| Script                                                   | O que faz                                                                                                                       |
| -------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| `V1__criar_tabelas.sql`                                  | Cria as tabelas, restrições e índices                                                                                           |
| `V2__categorias_padrao.sql`                              | Insere as 10 categorias                                                                                                         |
| `V3__habilita_busca_por_similaridade.sql`                | Habilita a extensão `pg_trgm` e o índice de similaridade nos apelidos                                                           |
| `V4__conteudo_da_embalagem_no_apelido.sql`               | Move o conteúdo da embalagem do produto para o apelido                                                                          |
| `V5__reconhecer_nota_duplicada_em_todos_os_caminhos.sql` | Cria `numero_nota` e `impressao_digital`, preenche as notas existentes (sem apagar duplicatas antigas) e cria os índices únicos |

## 5. Como os números das telas saem do banco

**Gasto do mês** é a soma de `nota.valor_a_pagar` no período (RN11).

**Gasto por categoria do mês** soma os itens pelo valor bruto. O item sem produto, ou de produto sem categoria, vem com categoria vazia e a API o chama de "Sem categoria":

```sql
SELECT c.id, c.nome, SUM(i.total)
FROM item_nota i
JOIN nota n           ON n.id = i.nota_id
LEFT JOIN produto p   ON p.id = i.produto_id
LEFT JOIN categoria c ON c.id = p.categoria_id
WHERE n.usuario_id = :usuarioId
  AND n.data_compra >= :inicioDoMes
  AND n.data_compra <  :inicioDoProximoMes
GROUP BY c.id, c.nome
ORDER BY SUM(i.total) DESC, c.nome;
```

Como a nota não diz a qual item o desconto se aplica, a soma das categorias é maior que o gasto do mês, e a diferença é mostrada como "Descontos" (RN11). A conta sempre fecha: **valor dos itens − descontos = gasto do mês**. Na nota do atacadista usada nos testes: itens R$ 589,91, desconto R$ 16,51, valor pago R$ 573,40.

**Preço comparável ([ADR 0006](decisoes/0006-precos-por-unidade-de-medida.md))**. O preço unitário impresso na nota é convertido para a unidade da família do item:

| Situação do item                   | Preço comparável                        | Exemplo                                       |
| ---------------------------------- | --------------------------------------- | --------------------------------------------- |
| Vendido por `KG`                   | o próprio preço unitário, por kg (peso) | Batata a R$ 6,99/kg                           |
| Embalagem com conteúdo em kg ou g  | preço ÷ conteúdo em kg (peso)           | `HAMB FRIBOI 672G` a R$ 11,99: R$ 17,84/kg    |
| Embalagem com conteúdo em l ou ml  | preço ÷ conteúdo em litros (volume)     | `ACH PIRAKIDS 200ML` a R$ 1,45: R$ 7,25/l     |
| Embalagem com conteúdo em unidades | preço ÷ unidades                        | `OVO BCO GDE C/20` a R$ 9,95: R$ 0,50 por ovo |
| Embalagem sem conteúdo informado   | o preço da embalagem                    | `LING CALAB PERD 1kg` a R$ 24,90 por pacote   |

O **preço de uma compra** é o menor preço por unidade do produto naquela loja e naquela nota. A comparação entre lojas usa o último preço de cada uma; "ficou mais caro" compara a última compra com a anterior na mesma loja.

## 6. Pontos de atenção

- **Comparar preço só faz sentido com produtos ligados.** Itens "para revisar" não entram nas comparações, e sem o conteúdo da embalagem o preço fica por embalagem.
- **A impressão digital depende da data.** Na versão do celular, uma data digitada errada impede o reconhecimento da nota repetida.
- **Duplicatas anteriores à V5** (se existirem) continuam no banco; só a mais antiga guarda os códigos repetidos.
- **Sacolas e itens parecidos** entram no gasto, mas podem ser excluídos das comparações (RN10, ainda a definir como marcar).
- **Notas de outros mercados** podem trazer campos que o modelo ainda não prevê (acréscimos, mais de uma forma de pagamento). Por isso as notas dos 6 mercados dos entrevistados devem ser testadas antes de fixar o modelo (risco R5).
- O modelo muda com o tempo: cada alteração vira um script de migração versionado no repositório.
