package com.gustavointech.compras.preco;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gustavointech.compras.nota.NotaRepository;
import com.gustavointech.compras.produto.Produto;
import com.gustavointech.compras.produto.ProdutoNaoEncontradoException;
import com.gustavointech.compras.produto.ProdutoRepository;

@Service
public class PrecoService {

    private final NotaRepository notas;
    private final ProdutoRepository produtos;

    public PrecoService(NotaRepository notas, ProdutoRepository produtos) {
        this.notas = notas;
        this.produtos = produtos;
    }

    // O histórico de preços e o "onde é mais barato" de um produto. A data de
    // referência (padrão: hoje)
    // serve para medir a idade de cada preço.
    @Transactional(readOnly = true)
    public PrecosProdutoResponse precosDoProduto(Long usuarioId, Long produtoId, LocalDate referencia) {
        Produto produto = produtos.findByIdAndUsuarioId(produtoId, usuarioId)
                .orElseThrow(ProdutoNaoEncontradoException::new);
        List<Observacao> observacoes = converter(notas.observacoesDePreco(usuarioId, produtoId));
        return AnalisePrecos.doProduto(produto.getId(), produto.getNome(), observacoes,
                referencia != null ? referencia : LocalDate.now());
    }

    // O "ficou mais caro" de todos os produtos do usuário
    @Transactional(readOnly = true)
    public List<VariacaoPrecoResponse> variacoes(Long usuarioId) {
        return AnalisePrecos.variacoes(converter(notas.observacoesDePrecoDoUsuario(usuarioId)));
    }

    // Transforma as linhas do banco em observações, convertendo cada preço para a
    // unidade da sua família.
    // Colunas: 0 id do item, 1 id da nota, 2 data (AAAA-MM-DD), 3 id da loja, 4
    // loja, 5 id do produto, 6 produto,
    // 7 nome original, 8 unidade do item, 9 preço unitário, 10 e 11 conteúdo do
    // apelido (vazios quando não informado)
    private static List<Observacao> converter(List<Object[]> linhas) {
        List<Observacao> lista = new ArrayList<>();
        for (Object[] linha : linhas) {
            BigDecimal precoDaNota = numero(linha[9]);
            BigDecimal conteudo = linha[10] == null ? null : numero(linha[10]);
            PrecoUnitario preco = CalculadoraPreco.calcular((String) linha[8], precoDaNota, conteudo,
                    (String) linha[11]);
            lista.add(new Observacao(
                    ((Number) linha[5]).longValue(),
                    (String) linha[6],
                    ((Number) linha[3]).longValue(),
                    (String) linha[4],
                    ((Number) linha[1]).longValue(),
                    ((Number) linha[0]).longValue(),
                    LocalDate.parse((String) linha[2]),
                    (String) linha[7],
                    preco));
        }
        return lista;
    }

    private static BigDecimal numero(Object valor) {
        return valor instanceof BigDecimal b ? b : new BigDecimal(valor.toString());
    }
}