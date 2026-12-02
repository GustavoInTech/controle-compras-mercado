package com.gustavointech.compras.preco;

// A "família" de um preço (ADR 0006): só se compara preço dentro da mesma família.
// Peso e volume já vêm por kg e por litro; unidade é o preço de um item (por exemplo, um ovo);
// embalagem é o preço do pacote inteiro, quando o conteúdo dele não foi informado.
enum FamiliaDePreco {

    PESO("KG"),
    VOLUME("L"),
    UNIDADE("UN"),
    EMBALAGEM("EMBALAGEM");

    private final String unidadeDePreco;

    FamiliaDePreco(String unidadeDePreco) {
        this.unidadeDePreco = unidadeDePreco;
    }

    // Como o preço é expresso: por KG, por L, por UN ou por EMBALAGEM
    String getUnidadeDePreco() {
        return unidadeDePreco;
    }
}