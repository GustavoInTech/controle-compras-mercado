package com.gustavointech.compras.produto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Ligar um nome (numa loja) a um produto que já existe, e informar (ou corrigir) o conteúdo da embalagem.
// Sem conteúdo no pedido, o conteúdo que o nome já tinha continua como estava.
public class AssociarRequest {

    @NotNull
    private Long mercadoId;

    @NotBlank
    @Size(max = 300)
    private String nomeNormalizado;

    @DecimalMin("0.001")
    @DecimalMax("99999999")
    @Digits(integer = 9, fraction = 3)
    private BigDecimal conteudoQuantidade;

    // G, KG, ML, L ou UN (em maiúsculas)
    @Pattern(regexp = "G|KG|ML|L|UN")
    private String conteudoUnidade;

    public Long getMercadoId() {
        return mercadoId;
    }

    public void setMercadoId(Long mercadoId) {
        this.mercadoId = mercadoId;
    }

    public String getNomeNormalizado() {
        return nomeNormalizado;
    }

    public void setNomeNormalizado(String nomeNormalizado) {
        this.nomeNormalizado = nomeNormalizado;
    }

    public BigDecimal getConteudoQuantidade() {
        return conteudoQuantidade;
    }

    public void setConteudoQuantidade(BigDecimal conteudoQuantidade) {
        this.conteudoQuantidade = conteudoQuantidade;
    }

    public String getConteudoUnidade() {
        return conteudoUnidade;
    }

    public void setConteudoUnidade(String conteudoUnidade) {
        this.conteudoUnidade = conteudoUnidade;
    }
}