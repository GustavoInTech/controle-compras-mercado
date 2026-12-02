package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.time.LocalDate;

// Uma compra do produto no histórico de preços
public class HistoricoPrecoResponse {

    private final LocalDate data;
    private final Long mercadoId;
    private final String mercado;
    private final BigDecimal preco;
    private final String nomeOriginal;

    public HistoricoPrecoResponse(LocalDate data, Long mercadoId, String mercado, BigDecimal preco,
            String nomeOriginal) {
        this.data = data;
        this.mercadoId = mercadoId;
        this.mercado = mercado;
        this.preco = preco;
        this.nomeOriginal = nomeOriginal;
    }

    public LocalDate getData() {
        return data;
    }

    public Long getMercadoId() {
        return mercadoId;
    }

    public String getMercado() {
        return mercado;
    }

    // Por kg, por litro, por unidade ou por embalagem (ver unidadeDePreco do
    // produto)
    public BigDecimal getPreco() {
        return preco;
    }

    // O nome do item na nota que gerou este preço
    public String getNomeOriginal() {
        return nomeOriginal;
    }
}