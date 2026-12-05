package com.gustavointech.compras.usuario;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

// Sem Spring e sem banco: o limite de tentativas de login (ADR 0008), com um relógio que avança quando o teste manda.
class LimitadorDeLoginTest {

    private static final Duration QUINZE_MINUTOS = Duration.ofMinutes(15);

    // Um relógio que só anda quando o teste manda
    private static class RelogioFalso extends Clock {
        private Instant agora = Instant.parse("2026-12-04T12:00:00Z");

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    // 3 erros por e-mail e 100 por endereço: o limite do endereço fica fora do
    // caminho, salvo nos testes dele
    private static LimitadorDeLogin limitador(RelogioFalso relogio) {
        return new LimitadorDeLogin(3, 100, QUINZE_MINUTOS, relogio);
    }

    private static void erra(LimitadorDeLogin limitador, String endereco, String email, int vezes) {
        for (int i = 0; i < vezes; i++) {
            limitador.registrarFalha(endereco, email);
        }
    }

    private static long espera(LimitadorDeLogin limitador, String endereco, String email) {
        try {
            limitador.verificar(endereco, email);
            return 0;
        } catch (MuitasTentativasException e) {
            return e.getSegundosParaTentarDeNovo();
        }
    }

    @Test
    void bloqueiaDepoisDoLimiteDeErrosDoMesmoEmail() {
        LimitadorDeLogin limitador = limitador(new RelogioFalso());

        erra(limitador, "1.1.1.1", "a@x.com", 2);
        assertDoesNotThrow(() -> limitador.verificar("1.1.1.1", "a@x.com"));

        erra(limitador, "1.1.1.1", "a@x.com", 1);
        assertEquals(900, espera(limitador, "1.1.1.1", "a@x.com"));
    }

    @Test
    void liberaQuandoAJanelaPassaEContaOsSegundosQueFaltam() {
        RelogioFalso relogio = new RelogioFalso();
        LimitadorDeLogin limitador = limitador(relogio);
        erra(limitador, "1.1.1.1", "a@x.com", 3);

        relogio.avancar(Duration.ofMinutes(5));
        assertEquals(600, espera(limitador, "1.1.1.1", "a@x.com"));

        relogio.avancar(Duration.ofMinutes(9).plusSeconds(59));
        assertEquals(1, espera(limitador, "1.1.1.1", "a@x.com"));

        relogio.avancar(Duration.ofSeconds(1));
        assertEquals(0, espera(limitador, "1.1.1.1", "a@x.com"));
    }

    @Test
    void aVagaAbreQuandoAFalhaMaisAntigaSaiDaJanela() {
        RelogioFalso relogio = new RelogioFalso();
        LimitadorDeLogin limitador = limitador(relogio);
        erra(limitador, "4.4.4.4", "c@x.com", 1);
        relogio.avancar(Duration.ofMinutes(10));
        erra(limitador, "4.4.4.4", "c@x.com", 2);

        // As três ainda estão na janela, mas a primeira sai em 5 minutos e abre uma
        // vaga
        assertEquals(300, espera(limitador, "4.4.4.4", "c@x.com"));
        relogio.avancar(Duration.ofMinutes(5));
        assertEquals(0, espera(limitador, "4.4.4.4", "c@x.com"));
    }

    @Test
    void oAcertoZeraOContadorDoEmailNaqueleEndereco() {
        LimitadorDeLogin limitador = limitador(new RelogioFalso());

        erra(limitador, "2.2.2.2", "b@x.com", 2);
        limitador.registrarSucesso("2.2.2.2", "b@x.com");
        erra(limitador, "2.2.2.2", "b@x.com", 2);

        // Sem o acerto no meio seriam 4 erros, e o limite é 3
        assertDoesNotThrow(() -> limitador.verificar("2.2.2.2", "b@x.com"));
    }

    @Test
    void quemErraDeUmEnderecoNaoTrancaAContaParaADonaQueEntraDeOutro() {
        LimitadorDeLogin limitador = limitador(new RelogioFalso());

        erra(limitador, "9.9.9.9", "vitima@x.com", 3);

        assertThrows(MuitasTentativasException.class, () -> limitador.verificar("9.9.9.9", "vitima@x.com"));
        assertDoesNotThrow(() -> limitador.verificar("8.8.8.8", "vitima@x.com"));
    }

    @Test
    void enderecoQueTestaMuitosEmailsDiferentesTambemEBloqueado() {
        LimitadorDeLogin limitador = new LimitadorDeLogin(3, 5, QUINZE_MINUTOS, new RelogioFalso());

        for (int i = 0; i < 5; i++) {
            limitador.registrarFalha("7.7.7.7", "pessoa" + i + "@x.com");
        }

        assertThrows(MuitasTentativasException.class, () -> limitador.verificar("7.7.7.7", "outra@x.com"));
        assertDoesNotThrow(() -> limitador.verificar("6.6.6.6", "outra@x.com"));
    }

    @Test
    void maiusculasEEspacosNaoDriblamOLimite() {
        LimitadorDeLogin limitador = limitador(new RelogioFalso());

        limitador.registrarFalha("5.5.5.5", "A@X.com ");
        limitador.registrarFalha("5.5.5.5", " a@x.com");
        limitador.registrarFalha("5.5.5.5", "a@x.COM");

        assertThrows(MuitasTentativasException.class, () -> limitador.verificar("5.5.5.5", "a@x.com"));
    }

    @Test
    void varreAsChavesVencidasParaNaoCrescerSemLimite() {
        RelogioFalso relogio = new RelogioFalso();
        LimitadorDeLogin limitador = new LimitadorDeLogin(5, 1_000_000, QUINZE_MINUTOS, relogio);

        // Cada falha cria duas chaves; mais de 5.000 falhas passam das 10.000 chaves
        for (int i = 0; i < 5200; i++) {
            limitador.registrarFalha("10.0." + (i / 250) + "." + (i % 250), "u" + i + "@x.com");
        }
        assertTrue(limitador.tamanho() > 10_000);

        relogio.avancar(Duration.ofMinutes(16));
        limitador.registrarFalha("1.2.3.4", "novo@x.com");

        assertEquals(2, limitador.tamanho());
    }

    @Test
    void aMensagemArredondaOsMinutosParaCima() {
        assertTrue(new MuitasTentativasException(900).getMessage().contains("15 minutos"));
        assertTrue(new MuitasTentativasException(1).getMessage().contains("1 minuto."));
        assertTrue(new MuitasTentativasException(61).getMessage().contains("2 minutos"));
    }
}