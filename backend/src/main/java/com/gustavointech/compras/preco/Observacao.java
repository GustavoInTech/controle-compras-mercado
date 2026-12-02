package com.gustavointech.compras.preco;

import java.time.LocalDate;

// Uma linha de nota ligada a um produto, já com o preço convertido: é a matéria-prima das comparações
final class Observacao {

    private final Long produtoId;
    private final String produto;
    private final Long mercadoId;
    private final String mercado;
    private final Long notaId;
    private final Long itemId;
    private final LocalDate data;
    private final String nomeOriginal;
    private final PrecoUnitario preco;

    Observacao(Long produtoId, String produto, Long mercadoId, String mercado, Long notaId, Long itemId,
            LocalDate data, String nomeOriginal, PrecoUnitario preco) {
        this.produtoId = produtoId;
        this.produto = produto;
        this.mercadoId = mercadoId;
        this.mercado = mercado;
        this.notaId = notaId;
        this.itemId = itemId;
        this.data = data;
        this.nomeOriginal = nomeOriginal;
        this.preco = preco;
    }

    Long getProdutoId() {
        return produtoId;
    }

    String getProduto() {
        return produto;
    }

    Long getMercadoId() {
        return mercadoId;
    }

    String getMercado() {
        return mercado;
    }

    Long getNotaId() {
        return notaId;
    }

    Long getItemId() {
        return itemId;
    }

    LocalDate getData() {
        return data;
    }

    String getNomeOriginal() {
        return nomeOriginal;
    }

    PrecoUnitario getPreco() {
        return preco;
    }
}