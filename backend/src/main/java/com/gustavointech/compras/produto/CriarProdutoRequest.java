package com.gustavointech.compras.produto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Criar um produto e, de uma vez, ligar a ele um nome que estava "para revisar" (e o conteúdo da embalagem).
// Os campos do apelido (mercadoId e nomeNormalizado) vão juntos ou nenhum deles. O conteúdo é do apelido:
// só vale junto com eles, e quantidade e unidade também vão juntas.
public class CriarProdutoRequest extends ProdutoRequest {

    private Long mercadoId;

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