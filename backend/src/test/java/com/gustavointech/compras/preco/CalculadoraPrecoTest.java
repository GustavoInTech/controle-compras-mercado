package com.gustavointech.compras.preco;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

// Sem Spring e sem banco: a conversão para kg, litro e unidade, com preços e conteúdos das notas reais (anonimizadas).
class CalculadoraPrecoTest {

    private static void confere(FamiliaDePreco familia, String valor, PrecoUnitario real) {
        assertEquals(familia, real.getFamilia());
        assertEquals(0, new BigDecimal(valor).compareTo(real.getValor()),
                "esperado " + valor + " mas veio " + real.getValor());
    }

    private static PrecoUnitario calcular(String unidade, String preco, String conteudo, String unidadeDoConteudo) {
        return CalculadoraPreco.calcular(unidade, new BigDecimal(preco),
                conteudo == null ? null : new BigDecimal(conteudo), unidadeDoConteudo);
    }

    @Test
    void itemVendidoPorKgJaTemPrecoPorKg() {
        confere(FamiliaDePreco.PESO, "6.99", calcular("KG", "6.99", null, null));
    }

    @Test
    void convertePacoteComConteudoParaKgLitroOuUnidade() {
        // FILE PEITO SEARA 1kg, a R$ 14,98 o pacote
        confere(FamiliaDePreco.PESO, "14.98", calcular("PC", "14.98", "1", "KG"));
        // HAMB FRIBOI 672G, a R$ 11,99: 11,99 / 0,672
        confere(FamiliaDePreco.PESO, "17.8423", calcular("PC", "11.99", "672", "G"));
        // ACH PIRAKIDS 200ML, a R$ 1,45: 1,45 / 0,2
        confere(FamiliaDePreco.VOLUME, "7.25", calcular("Un", "1.45", "200", "ML"));
        // OVO BCO GDE C/20, a R$ 9,95: cada ovo
        confere(FamiliaDePreco.UNIDADE, "0.4975", calcular("Un", "9.95", "20", "UN"));
        // Carvão de 3 kg a R$ 20,00
        confere(FamiliaDePreco.PESO, "6.6667", calcular("UN", "20.00", "3", "KG"));
    }

    @Test
    void semConteudoValidoOPrecoFicaPorEmbalagem() {
        confere(FamiliaDePreco.EMBALAGEM, "24.90", calcular("Un", "24.90", null, null));
        confere(FamiliaDePreco.EMBALAGEM, "5", calcular("Un", "5", "0", "G"));
        confere(FamiliaDePreco.EMBALAGEM, "5", calcular("Un", "5", "1", "XX"));
        confere(FamiliaDePreco.EMBALAGEM, "5", calcular(null, "5", null, null));
    }
}