package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.time.LocalDate;

// "Ficou mais caro" (RF15): a última compra do produto numa loja contra a compra anterior NA MESMA LOJA
public class VariacaoPrecoResponse {

    private final Long produtoId;
    private final String produto;
    private final Long mercadoId;
    private final String mercado;
    private final String unidadeDePreco;
    private final BigDecimal precoAnterior;
    private final LocalDate dataAnterior;
    private final BigDecimal precoAtual;
    private final LocalDate dataAtual;
    private final BigDecimal variacao;
    private final BigDecimal variacaoPercentual;

    public VariacaoPrecoResponse(Long produtoId, String produto, Long mercadoId, String mercado,
            String unidadeDePreco, BigDecimal precoAnterior, LocalDate dataAnterior,
            BigDecimal precoAtual, LocalDate dataAtual, BigDecimal variacao,
            BigDecimal variacaoPercentual) {
        this.produtoId = produtoId;
        this.produto = produto;
        this.mercadoId = mercadoId;
        this.mercado = mercado;
        this.unidadeDePreco = unidadeDePreco;
        this.precoAnterior = precoAnterior;
        this.dataAnterior = dataAnterior;
        this.precoAtual = precoAtual;
        this.dataAtual = dataAtual;
        this.variacao = variacao;
        this.variacaoPercentual = variacaoPercentual;
    }

    public Long getProdutoId() {
        return produtoId;
    }

    public String getProduto() {
        return produto;
    }

    public Long getMercadoId() {
        return mercadoId;
    }

    public String getMercado() {
        return mercado;
    }

    public String getUnidadeDePreco() {
        return unidadeDePreco;
    }

    public BigDecimal getPrecoAnterior() {
        return precoAnterior;
    }

    public LocalDate getDataAnterior() {
        return dataAnterior;
    }

    public BigDecimal getPrecoAtual() {
        return precoAtual;
    }

    public LocalDate getDataAtual() {
        return dataAtual;
    }

    // Positivo = ficou mais caro
    public BigDecimal getVariacao() {
        return variacao;
    }

    // Em %, com 1 casa decimal; vazio quando o preço anterior era zero
    public BigDecimal getVariacaoPercentual() {
        return variacaoPercentual;
    }
}