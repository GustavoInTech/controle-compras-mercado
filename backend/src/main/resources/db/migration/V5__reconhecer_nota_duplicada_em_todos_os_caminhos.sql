-- Reconhecer a MESMA nota em todos os caminhos (ADR 0007).
-- Antes, a nota guardava um único "identificador": a chave, ou cnpj|serie|numero, ou a impressão digital. Uma nota salva
-- pela versão com chave não guardava a impressão digital, e a mesma compra copiada depois da versão do celular passava.
-- Agora cada código tem a sua coluna e é único por usuário.
ALTER TABLE nota
ADD COLUMN numero_nota VARCHAR(40),
ADD COLUMN impressao_digital VARCHAR(64);

-- 1) numero_nota (CNPJ|série|número, sem zeros à esquerda) das notas que já existem: da chave de 44 dígitos
--    (série nas posições 23 a 25, número nas 26 a 34) ou do identificador no formato cnpj|serie|numero.
--    Se já houver notas repetidas (o furo antigo), só a mais antiga guarda o código: nada é apagado e a migração não falha.
WITH
    derivado AS (
        SELECT
            id,
            usuario_id,
            CASE
                WHEN chave_acesso IS NOT NULL THEN substr(chave_acesso, 7, 14) || '|' || COALESCE(
                    NULLIF(
                        ltrim(
                            substr(chave_acesso, 23, 3),
                            '0'
                        ),
                        ''
                    ),
                    '0'
                ) || '|' || COALESCE(
                    NULLIF(
                        ltrim(
                            substr(chave_acesso, 26, 9),
                            '0'
                        ),
                        ''
                    ),
                    '0'
                )
                WHEN identificador ~ '^[0-9]{14}[|][0-9]+[|][0-9]+$' THEN split_part (identificador, '|', 1) || '|' || COALESCE(
                    NULLIF(
                        ltrim(
                            split_part (identificador, '|', 2),
                            '0'
                        ),
                        ''
                    ),
                    '0'
                ) || '|' || COALESCE(
                    NULLIF(
                        ltrim(
                            split_part (identificador, '|', 3),
                            '0'
                        ),
                        ''
                    ),
                    '0'
                )
            END AS numero
        FROM nota
    ),
    primeiros AS (
        SELECT id, numero, ROW_NUMBER() OVER (
                PARTITION BY
                    usuario_id, numero
                ORDER BY id
            ) AS posicao
        FROM derivado
        WHERE
            numero IS NOT NULL
    )
UPDATE nota
SET
    numero_nota = primeiros.numero
FROM primeiros
WHERE
    primeiros.id = nota.id
    AND primeiros.posicao = 1;

-- 2) impressao_digital das notas que já existem. Se o identificador já é uma impressão digital (64 caracteres
--    hexadecimais), ela é aproveitada; senão é recalculada com a MESMA conta do Java (IdentificadorNota.impressaoDigital):
--    cnpj|data|valor a pagar|codigo:nome:quantidade:total de cada item, na ordem da nota, e SHA-256 em hexadecimal.
--    Números sem zeros à direita (trim_scale), e item sem código entra como a palavra null, como no Java.
WITH calculada AS (
    SELECT n.id, n.usuario_id,
           CASE
               WHEN n.identificador ~ '^[0-9a-f]{64}$' THEN n.identificador
               ELSE encode(sha256(convert_to(
                        m.cnpj || '|' || to_char(n.data_compra, 'YYYY-MM-DD') || '|' || trim_scale(n.valor_a_pagar)::text
                        || COALESCE((SELECT string_agg(
                                         '|' || COALESCE(i.codigo_mercado, 'null') || ':' || i.nome_normalizado
                                             || ':' || trim_scale(i.quantidade)::text || ':' || trim_scale(i.total)::text,
                                         '' ORDER BY i.id)
                                     FROM item_nota i WHERE i.nota_id = n.id), ''),
                        'UTF8')), 'hex')
           END AS impressao
    FROM nota n
    JOIN mercado m ON m.id = n.mercado_id
), primeiras AS (
    SELECT id, impressao, ROW_NUMBER() OVER (PARTITION BY usuario_id, impressao ORDER BY id) AS posicao
    FROM calculada
)
UPDATE nota SET impressao_digital = primeiras.impressao
FROM primeiras
WHERE primeiras.id = nota.id AND primeiras.posicao = 1;

-- 3) O formato dos códigos e a unicidade por usuário (só onde o código existe)
ALTER TABLE nota
ADD CONSTRAINT ck_nota_numero CHECK (
    numero_nota IS NULL
    OR numero_nota ~ '^[0-9]{14}[|][0-9]+[|][0-9]+$'
),
ADD CONSTRAINT ck_nota_impressao CHECK (
    impressao_digital IS NULL
    OR impressao_digital ~ '^[0-9a-f]{64}$'
);

CREATE UNIQUE INDEX ux_nota_usuario_chave ON nota (usuario_id, chave_acesso)
WHERE
    chave_acesso IS NOT NULL;

CREATE UNIQUE INDEX ux_nota_usuario_numero ON nota (usuario_id, numero_nota)
WHERE
    numero_nota IS NOT NULL;

CREATE UNIQUE INDEX ux_nota_usuario_impressao ON nota (usuario_id, impressao_digital)
WHERE
    impressao_digital IS NOT NULL;