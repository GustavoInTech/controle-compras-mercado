package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// As comparações de preço (ADR 0006), em Java puro e sem Spring: recebe as linhas de nota de um produto, já com o
// preço convertido, e devolve o histórico, o "onde é mais barato" e o "ficou mais caro".
//
// Regras:
//  - o preço de uma COMPRA é o menor preço por unidade pago pelo produto, naquela loja, naquela nota, naquela família;
//  - só se compara dentro da família da compra mais recente; as de outra família ficam de fora (e são contadas);
//  - "onde é mais barato": o último preço de cada loja, com a data; mais de 90 dias é "desatualizado";
//  - "ficou mais caro": a última compra numa loja contra a anterior na MESMA loja.
final class AnalisePrecos {

    static final int DIAS_ATE_DESATUALIZAR = 90;

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private static final Comparator<Compra> MAIS_ANTIGA_PRIMEIRO = Comparator.comparing((Compra c) -> c.data)
            .thenComparing(c -> c.notaId);

    private AnalisePrecos() {
    }

    // Histórico e comparação entre lojas de UM produto. A data de referência
    // (normalmente hoje) mede a idade do preço.
    static PrecosProdutoResponse doProduto(Long produtoId, String produto, List<Observacao> observacoes,
            LocalDate referencia) {
        List<Compra> compras = colapsar(observacoes);
        if (compras.isEmpty()) {
            return new PrecosProdutoResponse(produtoId, produto, null, List.of(), List.of(), 0);
        }

        FamiliaDePreco familia = maisRecente(compras).familia;
        List<Compra> daFamilia = new ArrayList<>();
        for (Compra c : compras) {
            if (c.familia == familia) {
                daFamilia.add(c);
            }
        }
        daFamilia.sort(MAIS_ANTIGA_PRIMEIRO);

        List<HistoricoPrecoResponse> historico = new ArrayList<>();
        // O último preço de cada loja: como a lista está em ordem cronológica, a última
        // a entrar vence
        Map<Long, Compra> ultimaPorLoja = new LinkedHashMap<>();
        for (Compra c : daFamilia) {
            historico.add(new HistoricoPrecoResponse(c.data, c.mercadoId, c.mercado, dois(c.preco), c.nomeOriginal));
            ultimaPorLoja.put(c.mercadoId, c);
        }

        BigDecimal menor = null;
        for (Compra c : ultimaPorLoja.values()) {
            if (menor == null || c.preco.compareTo(menor) < 0) {
                menor = c.preco;
            }
        }

        List<Compra> ordenadas = new ArrayList<>(ultimaPorLoja.values());
        ordenadas.sort(Comparator.comparing((Compra c) -> c.preco).thenComparing(c -> c.mercado));

        List<PrecoMercadoResponse> porMercado = new ArrayList<>();
        for (Compra c : ordenadas) {
            BigDecimal diferenca = c.preco.subtract(menor);
            long dias = Math.max(0, ChronoUnit.DAYS.between(c.data, referencia));
            porMercado.add(new PrecoMercadoResponse(c.mercadoId, c.mercado, dois(c.preco), c.data, dias,
                    dias > DIAS_ATE_DESATUALIZAR, c.preco.compareTo(menor) == 0, dois(diferenca),
                    percentual(diferenca, menor)));
        }

        return new PrecosProdutoResponse(produtoId, produto, familia.getUnidadeDePreco(), historico, porMercado,
                compras.size() - daFamilia.size());
    }

    // O "ficou mais caro" de vários produtos: uma linha por produto e loja com pelo
    // menos duas compras.
    // Da maior variação para a menor.
    static List<VariacaoPrecoResponse> variacoes(List<Observacao> observacoes) {
        Map<Long, List<Observacao>> porProduto = new LinkedHashMap<>();
        for (Observacao o : observacoes) {
            porProduto.computeIfAbsent(o.getProdutoId(), k -> new ArrayList<>()).add(o);
        }

        List<VariacaoPrecoResponse> resultado = new ArrayList<>();
        for (Map.Entry<Long, List<Observacao>> entrada : porProduto.entrySet()) {
            List<Compra> compras = colapsar(entrada.getValue());
            if (compras.isEmpty()) {
                continue;
            }
            String nomeDoProduto = entrada.getValue().get(0).getProduto();
            FamiliaDePreco familia = maisRecente(compras).familia;

            Map<Long, List<Compra>> porLoja = new LinkedHashMap<>();
            for (Compra c : compras) {
                if (c.familia == familia) {
                    porLoja.computeIfAbsent(c.mercadoId, k -> new ArrayList<>()).add(c);
                }
            }
            for (List<Compra> daLoja : porLoja.values()) {
                if (daLoja.size() < 2) {
                    continue;
                }
                daLoja.sort(MAIS_ANTIGA_PRIMEIRO.reversed());
                Compra atual = daLoja.get(0);
                Compra anterior = daLoja.get(1);
                BigDecimal variacao = atual.preco.subtract(anterior.preco);
                BigDecimal variacaoPercentual = anterior.preco.signum() == 0 ? null
                        : percentual(variacao, anterior.preco);
                resultado.add(new VariacaoPrecoResponse(entrada.getKey(), nomeDoProduto, atual.mercadoId,
                        atual.mercado, familia.getUnidadeDePreco(), dois(anterior.preco), anterior.data,
                        dois(atual.preco), atual.data, dois(variacao), variacaoPercentual));
            }
        }

        resultado.sort(Comparator
                .comparing(VariacaoPrecoResponse::getVariacaoPercentual,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(VariacaoPrecoResponse::getProduto)
                .thenComparing(VariacaoPrecoResponse::getMercado));
        return resultado;
    }

    // Junta as linhas da mesma nota, loja e família numa compra só, com o MENOR
    // preço (empate: a primeira linha)
    private static List<Compra> colapsar(List<Observacao> observacoes) {
        Map<String, Compra> compras = new LinkedHashMap<>();
        for (Observacao o : observacoes) {
            String chave = o.getMercadoId() + "|" + o.getNotaId() + "|" + o.getPreco().getFamilia();
            Compra existente = compras.get(chave);
            if (existente == null) {
                compras.put(chave, new Compra(o));
            } else {
                int comparacao = o.getPreco().getValor().compareTo(existente.preco);
                if (comparacao < 0 || (comparacao == 0 && o.getItemId() < existente.itemId)) {
                    compras.put(chave, new Compra(o));
                }
            }
        }
        return new ArrayList<>(compras.values());
    }

    private static Compra maisRecente(List<Compra> compras) {
        Compra maisRecente = compras.get(0);
        for (Compra c : compras) {
            if (MAIS_ANTIGA_PRIMEIRO.compare(c, maisRecente) > 0) {
                maisRecente = c;
            }
        }
        return maisRecente;
    }

    // parte / base em %, com 1 casa decimal
    private static BigDecimal percentual(BigDecimal parte, BigDecimal base) {
        if (base.signum() == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        return parte.multiply(CEM).divide(base, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal dois(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    // Uma compra: o menor preço do produto, numa loja, numa nota, numa família
    private static final class Compra {

        private final Long mercadoId;
        private final String mercado;
        private final Long notaId;
        private final Long itemId;
        private final LocalDate data;
        private final String nomeOriginal;
        private final FamiliaDePreco familia;
        private final BigDecimal preco;

        private Compra(Observacao o) {
            this.mercadoId = o.getMercadoId();
            this.mercado = o.getMercado();
            this.notaId = o.getNotaId();
            this.itemId = o.getItemId();
            this.data = o.getData();
            this.nomeOriginal = o.getNomeOriginal();
            this.familia = o.getPreco().getFamilia();
            this.preco = o.getPreco().getValor();
        }
    }
}