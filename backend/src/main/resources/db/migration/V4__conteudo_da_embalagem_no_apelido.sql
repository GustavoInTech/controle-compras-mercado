-- O conteúdo da embalagem (por exemplo 1 kg, 672 g, 200 ml, 20 unidades) é do NOME NUMA LOJA, e não do produto
-- (ADR 0006): duas lojas vendem tamanhos diferentes do mesmo produto. Por isso vai para o apelido.
-- As colunas do produto nunca foram usadas.
ALTER TABLE produto
DROP COLUMN conteudo_quantidade,
DROP COLUMN conteudo_unidade;

ALTER TABLE produto_apelido
ADD COLUMN conteudo_quantidade NUMERIC(12, 3),
ADD COLUMN conteudo_unidade VARCHAR(10),
-- Quantidade e unidade vão juntas ou nenhuma; a unidade é uma destas: g, kg, ml, l ou unidade.
-- Os IS NOT NULL são necessários: num CHECK, uma expressão que dá NULL (desconhecido) é ACEITA.
ADD CONSTRAINT ck_apelido_conteudo CHECK (
    (
        conteudo_quantidade IS NULL
        AND conteudo_unidade IS NULL
    )
    OR (
        conteudo_quantidade IS NOT NULL
        AND conteudo_unidade IS NOT NULL
        AND conteudo_quantidade > 0
        AND conteudo_unidade IN ('G', 'KG', 'ML', 'L', 'UN')
    )
);