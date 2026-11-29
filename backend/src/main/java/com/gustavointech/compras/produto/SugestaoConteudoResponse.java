package com.gustavointech.compras.produto;

import java.math.BigDecimal;

// O conteúdo que o sistema leu no nome do item. É só uma sugestão: o usuário confirma ou corrige.
public class SugestaoConteudoResponse {

    private final BigDecimal quantidade;
    private final String unidade;
    private final boolean ambiguo;

    public SugestaoConteudoResponse(BigDecimal quantidade, String unidade, boolean ambiguo) {
        this.quantidade = quantidade;
        this.unidade = unidade;
        this.ambiguo = ambiguo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    // G, KG, ML, L ou UN
    public String getUnidade() {
        return unidade;
    }

    // true quando o nome traz mais de uma medida diferente: vale conferir
    public boolean isAmbiguo() {
        return ambiguo;
    }
}