package com.gustavointech.compras.produto;

import java.math.BigDecimal;

// O conteúdo da embalagem lido no nome de um item, por exemplo 1 KG, 672 G, 200 ML ou 20 UN
final class ConteudoLido {

    private final BigDecimal quantidade;
    private final String unidade;
    private final boolean ambiguo;

    ConteudoLido(BigDecimal quantidade, String unidade, boolean ambiguo) {
        this.quantidade = quantidade;
        this.unidade = unidade;
        this.ambiguo = ambiguo;
    }

    BigDecimal getQuantidade() {
        return quantidade;
    }

    // Sempre uma destas: G, KG, ML, L ou UN
    String getUnidade() {
        return unidade;
    }

    // true quando o nome traz mais de uma medida diferente (por exemplo "250ML CHO
    // 15G"): o usuário confere
    boolean isAmbiguo() {
        return ambiguo;
    }
}