package com.gustavointech.compras.preco;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

// Sem Spring e sem banco: as comparações de preço, com os números das duas notas reais (anonimizadas).
class AnalisePrecosTest {

    private static final LocalDate REFERENCIA = LocalDate.of(2026, 11, 1);

    private static Observacao obs(long produto, String nomeProduto, long mercado, String nomeMercado, long nota,
            long item, String data, String nomeOriginal, String unidade, String preco,
            String conteudo, String unidadeDoConteudo) {
        return new Observacao(produto, nomeProduto, mercado, nomeMercado, nota, item, LocalDate.parse(data),
                nomeOriginal, CalculadoraPreco.calcular(unidade, new BigDecimal(preco),
                        conteudo == null ? null : new BigDecimal(conteudo), unidadeDoConteudo));
    }

    private static void assertValor(String esperado, BigDecimal real) {
        assertEquals(0, new BigDecimal(esperado).compareTo(real), "esperado " + esperado + " mas veio " + real);
    }

    // Linguiça: duas linhas na mesma nota do SENDAS (a fina por 215 g e a calabresa
    // por 1 kg) e duas compras no AREAL
    private static List<Observacao> linguica(boolean comConteudoNoSendas) {
        return new ArrayList<>(List.of(
                obs(1, "Linguica", 2, "SENDAS", 1, 1, "2026-10-03", "LING FIN PERD 215G", "PC", "8.85",
                        comConteudoNoSendas ? "215" : null, comConteudoNoSendas ? "G" : null),
                obs(1, "Linguica", 2, "SENDAS", 1, 2, "2026-10-03", "LING CALAB PERD 1kg", "UN", "24.90",
                        comConteudoNoSendas ? "1" : null, comConteudoNoSendas ? "KG" : null),
                obs(1, "Linguica", 1, "AREAL", 2, 3, "2026-09-20", "LINGUICA PERNIL CG S.KG", "KG", "21.99", null,
                        null),
                obs(1, "Linguica", 1, "AREAL", 3, 5, "2026-10-25", "LINGUICA PERNIL CG S.KG", "KG", "21.99", null,
                        null)));
    }

    private static List<Observacao> batata() {
        return List.of(
                obs(2, "Batata", 1, "AREAL", 2, 4, "2026-09-20", "Batata kg", "KG", "6.99", null, null),
                obs(2, "Batata", 1, "AREAL", 3, 6, "2026-10-25", "Batata kg", "KG", "7.99", null, null));
    }

    @Test
    void comparaAsLojasPeloUltimoPrecoDeCadaUma() {
        PrecosProdutoResponse r = AnalisePrecos.doProduto(1L, "Linguica", linguica(true), REFERENCIA);

        assertEquals("KG", r.getUnidadeDePreco());
        assertEquals(0, r.getComprasForaDaComparacao());
        assertEquals(3, r.getHistorico().size());
        assertEquals(LocalDate.of(2026, 9, 20), r.getHistorico().get(0).getData());
        assertEquals(LocalDate.of(2026, 10, 25), r.getHistorico().get(2).getData());

        PrecoMercadoResponse areal = r.getPorMercado().get(0);
        assertEquals("AREAL", areal.getMercado());
        assertTrue(areal.isMaisBarato());
        assertValor("21.99", areal.getPreco());
        assertValor("0", areal.getDiferenca());
        assertEquals(7, areal.getDiasDesdeACompra());

        PrecoMercadoResponse sendas = r.getPorMercado().get(1);
        assertEquals("SENDAS", sendas.getMercado());
        assertFalse(sendas.isMaisBarato());
        assertValor("24.90", sendas.getPreco());
        assertValor("2.91", sendas.getDiferenca());
        assertValor("13.2", sendas.getDiferencaPercentual());
        assertEquals(29, sendas.getDiasDesdeACompra());
    }

    @Test
    void juntaAsLinhasDaMesmaNotaNoMenorPreco() {
        PrecosProdutoResponse r = AnalisePrecos.doProduto(1L, "Linguica", linguica(true), REFERENCIA);

        // A linha fina custa R$ 41,16/kg e a calabresa R$ 24,90/kg: a compra do SENDAS
        // é uma só, pelo menor
        HistoricoPrecoResponse sendas = r.getHistorico().get(1);
        assertEquals("SENDAS", sendas.getMercado());
        assertValor("24.90", sendas.getPreco());
        assertEquals("LING CALAB PERD 1kg", sendas.getNomeOriginal());
    }

    @Test
    void marcaDesatualizadoSoDepoisDe90Dias() {
        // A compra do SENDAS foi em 03/10/2026: 90 dias depois é 01/01/2027
        PrecosProdutoResponse noLimite = AnalisePrecos.doProduto(1L, "Linguica", linguica(true),
                LocalDate.of(2027, 1, 1));
        PrecosProdutoResponse passou = AnalisePrecos.doProduto(1L, "Linguica", linguica(true),
                LocalDate.of(2027, 1, 2));

        assertFalse(noLimite.getPorMercado().get(1).isDesatualizado());
        assertTrue(passou.getPorMercado().get(1).isDesatualizado());

        PrecosProdutoResponse velho = AnalisePrecos.doProduto(1L, "Linguica", linguica(true),
                LocalDate.of(2027, 1, 15));
        assertEquals(82, velho.getPorMercado().get(0).getDiasDesdeACompra());
        assertFalse(velho.getPorMercado().get(0).isDesatualizado());
        assertEquals(104, velho.getPorMercado().get(1).getDiasDesdeACompra());
        assertTrue(velho.getPorMercado().get(1).isDesatualizado());
    }

    @Test
    void precosDeOutraFamiliaFicamDeForaEFicamContados() {
        // Sem o conteúdo informado, o SENDAS só tem preço por embalagem: não dá para
        // comparar com o preço por kg
        PrecosProdutoResponse r = AnalisePrecos.doProduto(1L, "Linguica", linguica(false), REFERENCIA);

        assertEquals("KG", r.getUnidadeDePreco());
        assertEquals(1, r.getComprasForaDaComparacao());
        assertEquals(1, r.getPorMercado().size());
        assertEquals("AREAL", r.getPorMercado().get(0).getMercado());
    }

    @Test
    void valeAFamiliaDaCompraMaisRecente() {
        List<Observacao> observacoes = List.of(
                obs(1, "X", 1, "AREAL", 2, 3, "2026-09-20", "Linguica kg", "KG", "21.99", null, null),
                obs(1, "X", 2, "SENDAS", 1, 1, "2026-10-03", "LING 1kg", "UN", "24.90", null, null));

        PrecosProdutoResponse r = AnalisePrecos.doProduto(1L, "X", observacoes, REFERENCIA);

        assertEquals("EMBALAGEM", r.getUnidadeDePreco());
        assertEquals(1, r.getComprasForaDaComparacao());
        assertEquals(1, r.getPorMercado().size());
    }

    @Test
    void produtoSemComprasDevolveListasVazias() {
        PrecosProdutoResponse r = AnalisePrecos.doProduto(9L, "Sem compras", List.of(), REFERENCIA);

        assertNull(r.getUnidadeDePreco());
        assertTrue(r.getHistorico().isEmpty());
        assertTrue(r.getPorMercado().isEmpty());
        assertEquals(0, r.getComprasForaDaComparacao());
    }

    @Test
    void variacaoComparaComACompraAnteriorNaMesmaLoja() {
        List<Observacao> todas = new ArrayList<>(linguica(true));
        todas.addAll(batata());

        List<VariacaoPrecoResponse> variacoes = AnalisePrecos.variacoes(todas);

        // O SENDAS tem uma compra só (as duas linhas da nota contam como uma): só o
        // AREAL tem variação
        assertEquals(2, variacoes.size());

        VariacaoPrecoResponse batata = variacoes.get(0);
        assertEquals("Batata", batata.getProduto());
        assertEquals("AREAL", batata.getMercado());
        assertEquals("KG", batata.getUnidadeDePreco());
        assertValor("6.99", batata.getPrecoAnterior());
        assertEquals(LocalDate.of(2026, 9, 20), batata.getDataAnterior());
        assertValor("7.99", batata.getPrecoAtual());
        assertEquals(LocalDate.of(2026, 10, 25), batata.getDataAtual());
        assertValor("1.00", batata.getVariacao());
        assertValor("14.3", batata.getVariacaoPercentual());

        // A linguiça no AREAL não mudou de preço: vem depois, por ordem de variação
        VariacaoPrecoResponse linguica = variacoes.get(1);
        assertEquals("Linguica", linguica.getProduto());
        assertValor("0", linguica.getVariacao());
        assertValor("0", linguica.getVariacaoPercentual());
    }

    @Test
    void semCompraAnteriorNaoHaVariacaoEPrecoAnteriorZeroNaoTemPercentual() {
        List<Observacao> umaSo = List.of(
                obs(4, "Uma so", 1, "AREAL", 1, 1, "2026-09-01", "X", "KG", "5.00", null, null));
        assertTrue(AnalisePrecos.variacoes(umaSo).isEmpty());

        List<Observacao> anteriorZero = List.of(
                obs(3, "Gratis", 1, "AREAL", 1, 1, "2026-09-01", "Brinde", "KG", "0.00", null, null),
                obs(3, "Gratis", 1, "AREAL", 2, 2, "2026-10-01", "Brinde", "KG", "5.00", null, null));
        VariacaoPrecoResponse v = AnalisePrecos.variacoes(anteriorZero).get(0);
        assertValor("5.00", v.getVariacao());
        assertNull(v.getVariacaoPercentual());
    }
}