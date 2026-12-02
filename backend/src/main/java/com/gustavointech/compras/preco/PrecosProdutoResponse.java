package com.gustavointech.compras.preco;

import java.util.List;

// O histórico de preços de um produto e a comparação entre as lojas, tudo na mesma unidade de preço
public class PrecosProdutoResponse {

    private final Long produtoId;
    private final String produto;
    private final String unidadeDePreco;
    private final List<HistoricoPrecoResponse> historico;
    private final List<PrecoMercadoResponse> porMercado;
    private final int comprasForaDaComparacao;

    public PrecosProdutoResponse(Long produtoId, String produto, String unidadeDePreco,
            List<HistoricoPrecoResponse> historico, List<PrecoMercadoResponse> porMercado,
            int comprasForaDaComparacao) {
        this.produtoId = produtoId;
        this.produto = produto;
        this.unidadeDePreco = unidadeDePreco;
        this.historico = historico;
        this.porMercado = porMercado;
        this.comprasForaDaComparacao = comprasForaDaComparacao;
    }

    public Long getProdutoId() {
        return produtoId;
    }

    public String getProduto() {
        return produto;
    }

    // KG, L, UN ou EMBALAGEM; vazia quando o produto ainda não tem compras
    public String getUnidadeDePreco() {
        return unidadeDePreco;
    }

    // Em ordem cronológica
    public List<HistoricoPrecoResponse> getHistorico() {
        return historico;
    }

    // Do mais barato para o mais caro
    public List<PrecoMercadoResponse> getPorMercado() {
        return porMercado;
    }

    // Compras que ficaram de fora porque o preço delas está em outra unidade (por
    // exemplo, sem o conteúdo da
    // embalagem informado). Informar o conteúdo no apelido as traz de volta.
    public int getComprasForaDaComparacao() {
        return comprasForaDaComparacao;
    }
}