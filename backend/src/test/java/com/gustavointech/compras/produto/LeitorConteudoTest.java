package com.gustavointech.compras.produto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.Test;

// Sem Spring e sem banco: só o leitor de conteúdo, com os nomes ORIGINAIS das duas notas reais (anonimizadas).
class LeitorConteudoTest {

    private static ConteudoLido ler(String nome) {
        Optional<ConteudoLido> lido = LeitorConteudo.ler(nome);
        assertTrue(lido.isPresent(), "deveria ler o conteúdo de: " + nome);
        return lido.get();
    }

    @Test
    void leOConteudoDosNomesDasNotasReais() {
        String[][] casos = {
                { "FILE PEITO SEARA 1kg", "1", "KG" }, { "CHIKEN BITS REZ 1kg", "1", "KG" },
                { "OVO BCO GDE C/20", "20", "UN" }, { "OVO BCO GDE PVC 20UN", "20", "UN" },
                { "BAT CONG CHIC 2kg", "2", "KG" }, { "MARG QUALY 1kg C/S", "1", "KG" },
                { "HAMB FRIBOI 672G", "672", "G" }, { "ACH PIRAKIDS 200ML", "200", "ML" },
                { "L FER CHAMY 450G TRA", "450", "G" }, { "L COND ITALAC 395G", "395", "G" },
                { "CR LEITE PIRAC 200G", "200", "G" }, { "LTE INT PIRAC 1L C/T", "1", "L" },
                { "B PRINGLES 104G ORIG", "104", "G" }, { "GUARAVITA GUARANA 1L", "1", "L" },
                { "CR CHANT 1L GRAN FIN", "1", "L" }, { "LING FIN PERD 215G", "215", "G" },
                { "F TR ROSA BCA 1kg", "1", "KG" }, { "PIZZA SEARA 440G MUSSA", "440", "G" },
                { "PIZ SEARA 460G CALAB", "460", "G" }, { "KINDER WHITE T2 39G", "39", "G" },
                { "CHOC SNICKERS 40G PE", "40", "G" }, { "C SAZON 32,5G BACON", "32.5", "G" },
                { "PO SORV APTI 120G CR", "120", "G" }, { "SAZON VERM 60G", "60", "G" },
                { "MILHO FUGINI SC 170G", "170", "G" }, { "MN HELLM DOY 400G", "400", "G" },
                { "SARD GC 75G OLEO", "75", "G" }, { "SARD GC 75G MOLHO", "75", "G" },
                { "LING CALAB PERD 1kg", "1", "KG" }, { "SUCRILHOS 280G ORIG", "280", "G" },
                { "YOPRO 250ML CHO 15G", "250", "ML" }, { "B FINI TUB 80G ARCO", "80", "G" },
                { "ANA MARIA 70G CEN/CH", "70", "G" }, { "ANA MARIA 70G CHOC", "70", "G" },
                { "ANA MARIA 70G BAUN", "70", "G" }, { "ANA MARIA 70G GOTAS", "70", "G" },
                { "BIS LV+PG- 302,4G BC", "302.4", "G" }, { "SALG DORIT 75G NACHO", "75", "G" },
                { "SALG DORIT 120G NACH", "120", "G" }, { "Carva Vegetal Itoror 3kg", "3", "KG" },
        };

        for (String[] caso : casos) {
            ConteudoLido lido = ler(caso[0]);
            assertEquals(0, new BigDecimal(caso[1]).compareTo(lido.getQuantidade()), caso[0]);
            assertEquals(caso[2], lido.getUnidade(), caso[0]);
        }
    }

    @Test
    void padronizaAsVariacoesDeEscritaEAsCasasDecimais() {
        assertEquals("L", ler("SUCO 1,5L").getUnidade());
        assertEquals("1.500", ler("SUCO 1,5L").getQuantidade().toPlainString());
        assertEquals("L", ler("REFRI 2LTS").getUnidade());
        assertEquals("G", ler("CAFE 500GR").getUnidade());
        assertEquals("UN", ler("OVO 12UND").getUnidade());
        assertEquals("ML", ler("AGUA 500 ML").getUnidade());
    }

    @Test
    void marcaComoAmbiguoQuandoOsNomesTemDuasMedidasDiferentes() {
        // 250 ML é a bebida, 15 G são os gramas de proteína: sugere a primeira e pede
        // conferência
        ConteudoLido yopro = ler("YOPRO 250ML CHO 15G");
        assertEquals("ML", yopro.getUnidade());
        assertTrue(yopro.isAmbiguo());
        assertTrue(ler("DETERGENTE 500ML C/12").isAmbiguo());
        assertFalse(ler("HAMB FRIBOI 672G").isAmbiguo());
    }

    @Test
    void naoLeMedidaOndeNaoHa() {
        String[] semMedida = { "Beterraba kg", "Cebola kg", "Cenoura kg", "Batata kg", "LINGUICA PERNIL CG S.KG",
                "Asa Frango Cg Copavel kg", "COSTELA P/CHURRASCO KG", "Contr Bovino kg",
                // Dimensões e multipacote não são conteúdo
                "SACOLA GREEN 40X50", "SAC 58X70 BIO VERDE", "SAC ASSA VD BI 48X55", "LEITE 12X1L", "SUCO 0 L", "" };

        for (String nome : semMedida) {
            assertTrue(LeitorConteudo.ler(nome).isEmpty(), "não deveria ler nada em: " + nome);
        }
        assertTrue(LeitorConteudo.ler(null).isEmpty());
    }
}