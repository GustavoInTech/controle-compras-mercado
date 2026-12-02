package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

// Converte o preço de um item da nota para um preço por kg, por litro ou por unidade (RN03 e ADR 0006).
// Java puro, sem Spring. Nunca recalcula o total da nota (RN01): só usa o preço unitário impresso nela.
final class CalculadoraPreco {

    private static final BigDecimal MIL = BigDecimal.valueOf(1000);
    private static final int CASAS = 4;

    private CalculadoraPreco() {
    }

    // unidadeDoItem: a unidade que a nota traz (KG, UN, PC...). O conteúdo
    // (quantidade e unidade) vem do apelido
    // e pode ser vazio. Sem conteúdo, o preço fica por EMBALAGEM.
    static PrecoUnitario calcular(String unidadeDoItem, BigDecimal precoUnitario,
            BigDecimal conteudoQuantidade, String conteudoUnidade) {
        String unidadeItem = unidadeDoItem == null ? "" : unidadeDoItem.strip().toUpperCase(Locale.ROOT);

        // Vendido por peso ou por volume: o preço da nota já é por kg ou por litro
        if (unidadeItem.equals("KG")) {
            return new PrecoUnitario(FamiliaDePreco.PESO, escala(precoUnitario));
        }
        if (unidadeItem.equals("L") || unidadeItem.equals("LT")) {
            return new PrecoUnitario(FamiliaDePreco.VOLUME, escala(precoUnitario));
        }

        // Vendido por embalagem: o conteúdo diz quanto vem nela
        if (conteudoQuantidade != null && conteudoQuantidade.signum() > 0 && conteudoUnidade != null) {
            switch (conteudoUnidade.toUpperCase(Locale.ROOT)) {
                case "KG":
                    return new PrecoUnitario(FamiliaDePreco.PESO, dividir(precoUnitario, conteudoQuantidade));
                case "G":
                    return new PrecoUnitario(FamiliaDePreco.PESO,
                            dividir(precoUnitario.multiply(MIL), conteudoQuantidade));
                case "L":
                    return new PrecoUnitario(FamiliaDePreco.VOLUME, dividir(precoUnitario, conteudoQuantidade));
                case "ML":
                    return new PrecoUnitario(FamiliaDePreco.VOLUME,
                            dividir(precoUnitario.multiply(MIL), conteudoQuantidade));
                case "UN":
                    return new PrecoUnitario(FamiliaDePreco.UNIDADE, dividir(precoUnitario, conteudoQuantidade));
                default:
                    break;
            }
        }
        return new PrecoUnitario(FamiliaDePreco.EMBALAGEM, escala(precoUnitario));
    }

    private static BigDecimal dividir(BigDecimal valor, BigDecimal divisor) {
        return valor.divide(divisor, CASAS, RoundingMode.HALF_UP);
    }

    private static BigDecimal escala(BigDecimal valor) {
        return valor.setScale(CASAS, RoundingMode.HALF_UP);
    }
}