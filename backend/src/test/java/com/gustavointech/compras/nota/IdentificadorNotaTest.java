package com.gustavointech.compras.nota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.gustavointech.compras.leitor.LeitorNfce;
import com.gustavointech.compras.leitor.NotaLida;

// Sem Spring e sem banco: os códigos que reconhecem uma nota (ADR 0007), com as notas reais (anonimizadas).
class IdentificadorNotaTest {

    private static final String CHAVE_ACOUGUE = "33261008710596000125651010000000011000000010";
    private static final LocalDate DIA = LocalDate.of(2026, 10, 25);

    private final LeitorNfce leitor = new LeitorNfce();

    private NotaLida ler(String arquivo) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/notas/" + arquivo)) {
            return leitor.ler(new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n"));
        }
    }

    // A mesma nota do computador, sem a linha da chave (sobram só o "Número" e a
    // "Série")
    private NotaLida lerSemChave() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/notas/acougue-computador.txt")) {
            String texto = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            return leitor.ler(texto.replaceAll("Chave de acesso:\\s*[\\d ]+", ""));
        }
    }

    @Test
    void oNumeroDaNotaVemDaChaveESemZeros() throws IOException {
        NotaLida computador = ler("acougue-computador.txt");

        // Série 101 e número 000000001 na chave viram 101 e 1
        assertEquals("08710596000125|101|1", IdentificadorNota.numeroNota(computador, CHAVE_ACOUGUE));
    }

    @Test
    void aVersaoSemChaveDaOMesmoNumeroDaNota() throws IOException {
        NotaLida semChave = lerSemChave();

        assertNull(semChave.getChaveAcesso());
        assertEquals("08710596000125|101|1", IdentificadorNota.numeroNota(semChave, null));
        assertEquals("08710596000125|101|1", IdentificadorNota.de(semChave, null));
    }

    @Test
    void aNotaDoCelularSemChaveNemNumeroNaoTemNumeroDaNota() throws IOException {
        NotaLida celular = ler("acougue-celular.txt");

        assertNull(IdentificadorNota.numeroNota(celular, null));
        // Mas com o link do QR Code ela ganha a chave, e com ela o número da nota
        String link = "https://exemplo.gov.br/consulta?p=" + CHAVE_ACOUGUE + "|2|1|1|" + "0".repeat(40);
        assertEquals("08710596000125|101|1",
                IdentificadorNota.codigos(celular, link, DIA).getNumeroNota());
    }

    @Test
    void aMesmaCompraEmDuasVersoesDaAMesmaImpressaoDigital() throws IOException {
        String doComputador = IdentificadorNota.impressaoDigital(ler("acougue-computador.txt"), DIA);
        String doCelular = IdentificadorNota.impressaoDigital(ler("acougue-celular.txt"), DIA);
        String doAtacadista = IdentificadorNota.impressaoDigital(ler("atacadista.txt"), LocalDate.of(2026, 10, 3));

        assertTrue(doComputador.matches("[0-9a-f]{64}"));
        assertEquals(doComputador, doCelular);
        assertNotEquals(doComputador, doAtacadista);
        // A data faz parte da conta: outro dia, outra compra
        assertNotEquals(doComputador,
                IdentificadorNota.impressaoDigital(ler("acougue-computador.txt"), DIA.plusDays(1)));
    }

    @Test
    void aImpressaoDigitalSoExisteQuandoADataEConhecida() throws IOException {
        NotaLida celular = ler("acougue-celular.txt");

        CodigosNota semData = IdentificadorNota.codigos(celular, null, null);
        assertNull(semData.getChave());
        assertNull(semData.getNumeroNota());
        assertNull(semData.getImpressaoDigital());
        assertNull(semData.getIdentificador());

        CodigosNota comData = IdentificadorNota.codigos(celular, null, DIA);
        assertNotNull(comData.getImpressaoDigital());
        assertEquals(comData.getImpressaoDigital(), comData.getIdentificador());
    }
}