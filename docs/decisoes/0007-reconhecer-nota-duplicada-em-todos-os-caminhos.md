# ADR 0007: Reconhecer a nota duplicada em todos os caminhos

|            |                |
| ---------- | -------------- |
| **Status** | Aceita         |
| **Data**   | (data de hoje) |

## Contexto

A nota guardava um único "identificador": a chave de 44 dígitos, ou CNPJ|série|número, ou, na falta dos dois, uma impressão digital do conteúdo (RN06). A versão da página copiada no computador traz a chave; a do celular não traz chave nem data. Uma nota salva pela versão com chave não guardava a impressão digital, então a mesma compra colada depois pela versão do celular não era reconhecida. O caminho inverso funcionava. Além disso, CNPJ|série|número e a chave nunca batiam entre si, embora a chave contenha a série e o número.

## Decisão

1. **Cada código tem a sua coluna e é único por usuário** (onde existe): chave_acesso, numero_nota e impressao_digital. O identificador continua como código principal.
2. **A nota é "já registrada" se QUALQUER um dos seus códigos bater** com uma nota do mesmo usuário, na prévia e no salvamento.
3. **numero_nota é CNPJ|série|número sem zeros à esquerda**, tirado da chave quando ela existe (série nas posições 23 a 25, número nas 26 a 34) ou das linhas "Número" e "Série" do texto. As duas versões da página geram o mesmo código.
4. **A impressão digital é sempre guardada ao salvar** (a data já é conhecida nesse momento). A conta dela é congelada: mudá-la exige uma migração que recalcule todas as notas.
5. **A migração preenche as notas existentes e não apaga nada:** se já houver notas repetidas, só a mais antiga guarda o código repetido.

## Alternativas consideradas

| Alternativa                                                                | Por que não                                                                                            |
| -------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| Manter um único identificador e conferir os três códigos na hora de salvar | É o que existia: a nota salva só guardava um dos códigos, e os outros nunca eram conferidos contra ela |
| Um único índice composto por (usuário, chave, número, impressão)           | Só barra quando TODOS são iguais, e a duplicata costuma ter só um código em comum                      |
| Pedir ao usuário que decida cada suspeita                                  | Atrapalha o registro rápido (RNF01) e a maioria das suspeitas é duplicata de verdade                   |

## Consequências

**Positivas:** a mesma compra é reconhecida em qualquer ordem de cópia das versões; a trava vem do banco (índices únicos), e não só do código; as notas antigas são aproveitadas.

**Negativas e cuidados:**

- A impressão digital depende da data informada: uma data errada na versão do celular impede o reconhecimento.
- A conta da impressão digital passa a existir também em SQL (na migração V5) e deve continuar igual à do Java.
- Duplicatas que já existiam continuam no banco; só deixam de ser reconhecidas por um dos códigos.
- Duas colunas novas na tabela nota.

**Quando revisar:** se a conta da impressão digital precisar mudar; se a página da Fazenda passar a trazer a chave também na versão do celular (a impressão digital deixaria de ser tão necessária).
