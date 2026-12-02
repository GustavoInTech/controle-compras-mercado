package com.gustavointech.compras.preco;

import java.math.BigDecimal;

// Um preço já convertido para a unidade da sua família (por exemplo R$ 41,1628 por kg), com 4 casas decimais
final class PrecoUnitario {

    private final FamiliaDePreco familia;
    private final BigDecimal valor;

    PrecoUnitario(FamiliaDePreco familia, BigDecimal valor) {
        this.familia = familia;
        this.valor = valor;
    }

    FamiliaDePreco getFamilia() {
        return familia;
    }

    BigDecimal getValor() {
        return valor;
    }
}