package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.time.LocalDate;

// O último preço do produto numa loja, para a comparação "onde é mais barato"
public class PrecoMercadoResponse {

    private final Long mercadoId;
    private final String mercado;
    private final BigDecimal preco;
    private final LocalDate data;
    private final long diasDesdeACompra;
    private final boolean desatualizado;
    private final boolean maisBarato;
    private final BigDecimal diferenca;
    private final BigDecimal diferencaPercentual;

    public PrecoMercadoResponse(Long mercadoId, String mercado, BigDecimal preco, LocalDate data,
            long diasDesdeACompra, boolean desatualizado, boolean maisBarato,
            BigDecimal diferenca, BigDecimal diferencaPercentual) {
        this.mercadoId = mercadoId;
        this.mercado = mercado;
        this.preco = preco;
        this.data = data;
        this.diasDesdeACompra = diasDesdeACompra;
        this.desatualizado = desatualizado;
        this.maisBarato = maisBarato;
        this.diferenca = diferenca;
        this.diferencaPercentual = diferencaPercentual;
    }

    public Long getMercadoId() {
        return mercadoId;
    }

    public String getMercado() {
        return mercado;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public LocalDate getData() {
        return data;
    }

    public long getDiasDesdeACompra() {
        return diasDesdeACompra;
    }

    // true quando a última compra nesta loja tem mais de 90 dias: o preço pode já
    // ter mudado
    public boolean isDesatualizado() {
        return desatualizado;
    }

    public boolean isMaisBarato() {
        return maisBarato;
    }

    // Quanto este preço é maior que o mais barato (0 para o mais barato)
    public BigDecimal getDiferenca() {
        return diferenca;
    }

    // O mesmo, em %, com 1 casa decimal
    public BigDecimal getDiferencaPercentual() {
        return diferencaPercentual;
    }
}