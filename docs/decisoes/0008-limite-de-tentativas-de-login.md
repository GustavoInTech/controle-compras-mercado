# ADR 0008: Limite de tentativas de login

|            |                |
| ---------- | -------------- |
| **Status** | Aceita         |
| **Data**   | (data de hoje) |

## Contexto

O login aceita qualquer número de tentativas, então alguém pode ficar testando senhas de uma conta (ou de muitas contas) sem custo. O hash BCrypt deixa cada tentativa lenta, mas não impede o ataque. A revisão de segurança deixou este item como o principal pendente antes de abrir o sistema ao público.

## Decisão

1. **Limitar as tentativas ERRADAS**, em janela deslizante de 15 minutos, com dois contadores independentes:
   - **par (endereço + e-mail):** 5 erros;
   - **endereço sozinho:** 50 erros.
2. **A verificação vem antes de conferir a senha:** quem já errou demais espera, mesmo que agora acerte, e a resposta não revela se a senha estava certa. O e-mail usado na chave é o que foi digitado, existindo conta ou não, então o limite não revela quais e-mails têm conta.
3. **Bloqueio responde 429** com o cabeçalho Retry-After.
4. **Um login que acerta zera o contador do par** (o do endereço continua).
5. **Tentativas já bloqueadas não são contadas**, para o bloqueio não se alongar sozinho.
6. **Os contadores ficam na memória**, e os números são configuráveis no application.properties (compras.login.\*).

## Alternativas consideradas

| Alternativa                                           | Por que não                                                                                    |
| ----------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| Bloquear só por e-mail                                | Qualquer pessoa trancaria a conta de outra errando a senha de propósito                        |
| Bloquear só por endereço                              | Uma casa inteira (mesmo IP) dividiria o limite, e quem tem muitos endereços escapa             |
| CAPTCHA                                               | Depende de serviço externo e atrapalha o uso rápido (RNF01)                                    |
| Contadores no banco de dados                          | Mais robusto com vários servidores, mas hoje há um só, e cada login errado viraria uma escrita |
| Biblioteca de limite de taxa (Bucket4j, Resilience4j) | Mais uma dependência para uma regra de 100 linhas; vale reavaliar se o sistema crescer         |
| Limite no servidor de entrada (nginx)                 | Continua recomendado no deploy, em complemento; não substitui o do sistema                     |

## Consequências

**Positivas:** adivinhar a senha de uma conta fica limitado a 5 tentativas a cada 15 minutos por endereço; a dona da conta não é trancada por quem erra de fora; a lógica é pura e testada com relógio falso.

**Negativas e cuidados:**

- Reiniciar o servidor zera os contadores, e com mais de um servidor cada um conta separado.
- Atrás de um proxy, o endereço visto é o do proxy, a menos que ele seja configurado para repassar o endereço real (server.forward-headers-strategy e a lista de proxies confiáveis). Sem isso, todos parecem um endereço só.
- Quem usa muitos endereços (uma rede de máquinas) não é barrado pelo par; o BCrypt e a senha mínima são a defesa nesse caso.
- Outros lugares que pedem a senha (excluir a conta) não têm limite próprio; exigem sessão ativa.

**Quando revisar:** ao hospedar com mais de um servidor ou atrás de um proxy; se o cadastro passar a ser alvo de abuso (o mesmo mecanismo serve).
