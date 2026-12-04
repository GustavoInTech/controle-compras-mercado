package com.gustavointech.compras.leitor;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.Test;

// Segurança: o leitor processa um texto que o usuário controla, então um texto montado de propósito não pode
// travar o servidor (expressões regulares com tempo explosivo). O tamanho abaixo é o máximo que a API aceita.
// Antes da correção, o primeiro caso levava minutos; agora leva milissegundos.
class LeitorNfceDesempenhoTest {

    private static final int TAMANHO = 100_000;
    private static final Duration LIMITE = Duration.ofSeconds(5);

    private final LeitorNfce leitor = new LeitorNfce();

    private void leComLimite(String texto) {
        assertTimeoutPreemptively(LIMITE, () -> assertNotNull(leitor.ler(texto)));
    }

    private String lerArquivo(String nome) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/notas/" + nome)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    @Test
    void codigoSemFecharSeguidoDeMuitosEspacos() {
        // O caso que levava tempo cúbico: "(Código:" sem o ")" e depois milhares de
        // espaços
        leComLimite("a (Código: " + " ".repeat(TAMANHO));
    }

    @Test
    void muitasLinhasComCodigoSemFechar() {
        leComLimite("x (Código:\n".repeat(TAMANHO / 11));
    }

    @Test
    void linhasGigantesEEntradasEstranhas() {
        leComLimite(" ".repeat(TAMANHO) + "x");
        leComLimite("Forma de pagamento Valor pago R$\n" + " ".repeat(TAMANHO) + "x");
        leComLimite("a (Código: 1 )\nQtde.: " + "1".repeat(TAMANHO));
        leComLimite("(Código: ".repeat(TAMANHO / 9));
    }

    @Test
    void asNotasReaisContinuamSendoLidasRapido() throws IOException {
        String[] textos = { lerArquivo("acougue-computador.txt"), lerArquivo("acougue-celular.txt"),
                lerArquivo("atacadista.txt") };

        assertTimeoutPreemptively(LIMITE, () -> {
            for (int i = 0; i < 100; i++) {
                for (String texto : textos) {
                    assertNotNull(leitor.ler(texto));
                }
            }
        });
    }
}