package com.gustavointech.compras.produto;

import java.math.BigDecimal;

// Um nome (numa loja) ligado a um produto, com o conteúdo da embalagem, quando informado
public class ApelidoResponse {

    private final Long id;
    private final Long mercadoId;
    private final String mercado;
    private final String nomeNormalizado;
    private final BigDecimal conteudoQuantidade;
    private final String conteudoUnidade;

    public ApelidoResponse(Long id, Long mercadoId, String mercado, String nomeNormalizado,
            BigDecimal conteudoQuantidade, String conteudoUnidade) {
        this.id = id;
        this.mercadoId = mercadoId;
        this.mercado = mercado;
        this.nomeNormalizado = nomeNormalizado;
        this.conteudoQuantidade = conteudoQuantidade;
        this.conteudoUnidade = conteudoUnidade;
    }

    public Long getId() {
        return id;
    }

    public Long getMercadoId() {
        return mercadoId;
    }

    public String getMercado() {
        return mercado;
    }

    public String getNomeNormalizado() {
        return nomeNormalizado;
    }

    // null quando o conteúdo não foi informado
    public BigDecimal getConteudoQuantidade() {
        return conteudoQuantidade;
    }

    public String getConteudoUnidade() {
        return conteudoUnidade;
    }
}