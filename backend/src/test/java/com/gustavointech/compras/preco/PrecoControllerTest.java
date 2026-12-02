package com.gustavointech.compras.preco;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import com.gustavointech.compras.mercado.MercadoRepository;

// Histórico de preços, "onde é mais barato" e "ficou mais caro" de ponta a ponta, com notas reais (anonimizadas).
// @Transactional desfaz tudo ao fim de cada teste.
@SpringBootTest
@Transactional
class PrecoControllerTest {

    private static final String CNPJ_AREAL = "08710596000125";
    private static final String CNPJ_SENDAS = "06057223033266";
    private static final String AREAL = "ACOUGUE E MERC AREAL DE RIO DAS PEDRAS LTDA-ME";
    private static final String SENDAS = "SENDAS DISTRIBUIDORA S/A";

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private MercadoRepository mercados;

    private MockMvc mockMvc;

    @BeforeEach
    void montar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private String lerArquivo(String nome) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/notas/" + nome)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    // A nota do açougue (versão do celular) com a batata mais cara: R$ 7,99 o kg, e
    // o total da nota ajustado
    // (4,92 vira 5,63, e 196,80 vira 197,51), para a conta continuar fechando
    private String acougueComBatataMaisCara() throws IOException {
        return lerArquivo("acougue-celular.txt")
                .replace("6,99 \tVl. Total\n4,92", "7,99 \tVl. Total\n5,63")
                .replace("Valor a pagar R$:196,80", "Valor a pagar R$:197,51")
                .replace("Cartão de Crédito196,80", "Cartão de Crédito197,51");
    }

    // Transforma um texto em um valor JSON (com aspas, \n, \t etc.)
    private static String aspas(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }

    // Cadastra um usuário novo, faz login e devolve a sessão
    private MockHttpSession entrar() throws Exception {
        String credenciais = "{\"email\":\"teste-" + UUID.randomUUID() + "@teste.com\",\"senha\":\"senha-forte-123\"}";

        mockMvc.perform(post("/api/auth/cadastro").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(credenciais))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(credenciais))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    private void salvarTexto(MockHttpSession sessao, String texto, String data) throws Exception {
        String json = "{\"texto\":" + aspas(texto) + (data == null ? "" : ",\"data\":\"" + data + "\"") + "}";
        mockMvc.perform(post("/api/notas").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    // As três notas do cenário: SENDAS em 03/10, AREAL em 20/09 (preços originais)
    // e AREAL em 25/10 (batata mais cara)
    private void salvarAsTresNotas(MockHttpSession sessao) throws Exception {
        salvarTexto(sessao, lerArquivo("atacadista.txt"), null);
        salvarTexto(sessao, lerArquivo("acougue-celular.txt"), "2026-09-20");
        salvarTexto(sessao, acougueComBatataMaisCara(), "2026-10-25");
    }

    private long idMercado(String cnpj) {
        return mercados.findByCnpj(cnpj).orElseThrow().getId();
    }

    private static long numero(String json, String campo) {
        Matcher m = Pattern.compile("\"" + campo + "\":(\\d+)").matcher(json);
        assertTrue(m.find(), "não achei " + campo + " em: " + json);
        return Long.parseLong(m.group(1));
    }

    // Cria um produto, já ligando a ele um nome de uma loja se mercadoId vier
    private long criarProduto(MockHttpSession sessao, String nome, Long mercadoId, String nomeNormalizado)
            throws Exception {
        StringBuilder json = new StringBuilder("{\"nome\":" + aspas(nome));
        if (mercadoId != null) {
            json.append(",\"mercadoId\":").append(mercadoId).append(",\"nomeNormalizado\":")
                    .append(aspas(nomeNormalizado));
        }
        String corpo = mockMvc.perform(post("/api/produtos").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json.append("}").toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return numero(corpo, "id");
    }

    // Liga mais um nome de uma loja ao produto, com ou sem conteúdo da embalagem
    private void associar(MockHttpSession sessao, long produtoId, long mercadoId, String nome, String quantidade,
            String unidade) throws Exception {
        StringBuilder json = new StringBuilder("{\"mercadoId\":" + mercadoId + ",\"nomeNormalizado\":" + aspas(nome));
        if (quantidade != null) {
            json.append(",\"conteudoQuantidade\":").append(quantidade).append(",\"conteudoUnidade\":")
                    .append(aspas(unidade));
        }
        mockMvc.perform(post("/api/produtos/" + produtoId + "/apelidos").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json.append("}").toString()))
                .andExpect(status().isOk());
    }

    // A linguiça: o nome do AREAL (vendido por kg) e os dois do SENDAS (por pacote,
    // com o conteúdo informado)
    private long criarLinguicaComConteudo(MockHttpSession sessao) throws Exception {
        long linguica = criarProduto(sessao, "Linguica", idMercado(CNPJ_AREAL), "LINGUICA PERNIL CG S KG");
        associar(sessao, linguica, idMercado(CNPJ_SENDAS), "LING CALAB PERD 1KG", "1", "KG");
        associar(sessao, linguica, idMercado(CNPJ_SENDAS), "LING FIN PERD 215G", "215", "G");
        return linguica;
    }

    @Test
    void semLoginDevolve401() throws Exception {
        mockMvc.perform(get("/api/produtos/variacoes")).andExpect(status().isUnauthorized());
    }

    @Test
    void produtoDeOutroUsuarioDevolve404() throws Exception {
        MockHttpSession dono = entrar();
        long produtoId = criarProduto(dono, "Batata", null, null);

        MockHttpSession intruso = entrar();
        mockMvc.perform(get("/api/produtos/" + produtoId + "/precos").session(intruso))
                .andExpect(status().isNotFound());
    }

    @Test
    void produtoSemComprasDevolveListasVazias() throws Exception {
        MockHttpSession sessao = entrar();
        long produtoId = criarProduto(sessao, "Batata", null, null);

        mockMvc.perform(get("/api/produtos/" + produtoId + "/precos").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadeDePreco").doesNotExist())
                .andExpect(jsonPath("$.historico.length()").value(0))
                .andExpect(jsonPath("$.porMercado.length()").value(0))
                .andExpect(jsonPath("$.comprasForaDaComparacao").value(0));
    }

    @Test
    void historicoEPrecoDeUmaLojaSo() throws Exception {
        MockHttpSession sessao = entrar();
        salvarAsTresNotas(sessao);
        long batata = criarProduto(sessao, "Batata", idMercado(CNPJ_AREAL), "BATATA KG");

        mockMvc.perform(get("/api/produtos/" + batata + "/precos").param("referencia", "2026-11-01").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadeDePreco").value("KG"))
                .andExpect(jsonPath("$.historico.length()").value(2))
                .andExpect(jsonPath("$.historico[0].data").value("2026-09-20"))
                .andExpect(jsonPath("$.historico[0].preco").value(6.99))
                .andExpect(jsonPath("$.historico[1].data").value("2026-10-25"))
                .andExpect(jsonPath("$.historico[1].preco").value(7.99))
                .andExpect(jsonPath("$.porMercado.length()").value(1))
                .andExpect(jsonPath("$.porMercado[0].preco").value(7.99))
                .andExpect(jsonPath("$.porMercado[0].data").value("2026-10-25"))
                .andExpect(jsonPath("$.porMercado[0].diasDesdeACompra").value(7))
                .andExpect(jsonPath("$.porMercado[0].desatualizado").value(false))
                .andExpect(jsonPath("$.porMercado[0].maisBarato").value(true))
                .andExpect(jsonPath("$.porMercado[0].diferenca").value(0.0));
    }

    @Test
    void comparaLojasPorKgComOConteudoDaEmbalagem() throws Exception {
        MockHttpSession sessao = entrar();
        salvarAsTresNotas(sessao);
        long linguica = criarLinguicaComConteudo(sessao);

        mockMvc.perform(get("/api/produtos/" + linguica + "/precos").param("referencia", "2026-11-01").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadeDePreco").value("KG"))
                .andExpect(jsonPath("$.comprasForaDaComparacao").value(0))
                // Histórico em ordem de data; a compra do SENDAS usa o menor preço por kg (a
                // calabresa)
                .andExpect(jsonPath("$.historico.length()").value(3))
                .andExpect(jsonPath("$.historico[0].data").value("2026-09-20"))
                .andExpect(jsonPath("$.historico[1].data").value("2026-10-03"))
                .andExpect(jsonPath("$.historico[1].preco").value(24.9))
                .andExpect(jsonPath("$.historico[1].nomeOriginal").value("LING CALAB PERD 1kg"))
                .andExpect(jsonPath("$.historico[2].data").value("2026-10-25"))
                // Do mais barato para o mais caro
                .andExpect(jsonPath("$.porMercado.length()").value(2))
                .andExpect(jsonPath("$.porMercado[0].mercado").value(AREAL))
                .andExpect(jsonPath("$.porMercado[0].preco").value(21.99))
                .andExpect(jsonPath("$.porMercado[0].maisBarato").value(true))
                .andExpect(jsonPath("$.porMercado[0].diasDesdeACompra").value(7))
                .andExpect(jsonPath("$.porMercado[1].mercado").value(SENDAS))
                .andExpect(jsonPath("$.porMercado[1].preco").value(24.9))
                .andExpect(jsonPath("$.porMercado[1].maisBarato").value(false))
                .andExpect(jsonPath("$.porMercado[1].diferenca").value(2.91))
                .andExpect(jsonPath("$.porMercado[1].diferencaPercentual").value(13.2))
                .andExpect(jsonPath("$.porMercado[1].diasDesdeACompra").value(29));
    }

    @Test
    void marcaDesatualizadoPelaDataDeReferencia() throws Exception {
        MockHttpSession sessao = entrar();
        salvarAsTresNotas(sessao);
        long linguica = criarLinguicaComConteudo(sessao);

        // 15/01/2027: o AREAL (25/10) tem 82 dias; o SENDAS (03/10) tem 104
        mockMvc.perform(get("/api/produtos/" + linguica + "/precos").param("referencia", "2027-01-15").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.porMercado[0].diasDesdeACompra").value(82))
                .andExpect(jsonPath("$.porMercado[0].desatualizado").value(false))
                .andExpect(jsonPath("$.porMercado[1].diasDesdeACompra").value(104))
                .andExpect(jsonPath("$.porMercado[1].desatualizado").value(true));
    }

    @Test
    void compraSemConteudoDeOutraFamiliaFicaDeFora() throws Exception {
        MockHttpSession sessao = entrar();
        salvarAsTresNotas(sessao);
        // Os nomes do SENDAS são ligados SEM o conteúdo da embalagem: o preço deles é
        // por pacote, e não por kg
        long linguica = criarProduto(sessao, "Linguica", idMercado(CNPJ_AREAL), "LINGUICA PERNIL CG S KG");
        associar(sessao, linguica, idMercado(CNPJ_SENDAS), "LING CALAB PERD 1KG", null, null);
        associar(sessao, linguica, idMercado(CNPJ_SENDAS), "LING FIN PERD 215G", null, null);

        mockMvc.perform(get("/api/produtos/" + linguica + "/precos").param("referencia", "2026-11-01").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadeDePreco").value("KG"))
                .andExpect(jsonPath("$.comprasForaDaComparacao").value(1))
                .andExpect(jsonPath("$.porMercado.length()").value(1))
                .andExpect(jsonPath("$.porMercado[0].mercado").value(AREAL));
    }

    @Test
    void listaOsProdutosQueMudaramDePreco() throws Exception {
        MockHttpSession sessao = entrar();
        salvarAsTresNotas(sessao);
        criarLinguicaComConteudo(sessao);
        criarProduto(sessao, "Batata", idMercado(CNPJ_AREAL), "BATATA KG");

        mockMvc.perform(get("/api/produtos/variacoes").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                // A maior variação primeiro: a batata, de 6,99 para 7,99
                .andExpect(jsonPath("$[0].produto").value("Batata"))
                .andExpect(jsonPath("$[0].mercado").value(AREAL))
                .andExpect(jsonPath("$[0].unidadeDePreco").value("KG"))
                .andExpect(jsonPath("$[0].precoAnterior").value(6.99))
                .andExpect(jsonPath("$[0].dataAnterior").value("2026-09-20"))
                .andExpect(jsonPath("$[0].precoAtual").value(7.99))
                .andExpect(jsonPath("$[0].dataAtual").value("2026-10-25"))
                .andExpect(jsonPath("$[0].variacao").value(1.0))
                .andExpect(jsonPath("$[0].variacaoPercentual").value(14.3))
                // A linguiça no mercado X não mudou; o SENDAS tem uma compra só e não aparece
                .andExpect(jsonPath("$[1].produto").value("Linguica"))
                .andExpect(jsonPath("$[1].mercado").value(AREAL))
                .andExpect(jsonPath("$[1].variacao").value(0.0))
                .andExpect(jsonPath("$[1].variacaoPercentual").value(0.0));
    }

    @Test
    void asVariacoesSaoSoDoProprioUsuario() throws Exception {
        MockHttpSession dono = entrar();
        salvarAsTresNotas(dono);
        criarProduto(dono, "Batata", idMercado(CNPJ_AREAL), "BATATA KG");

        MockHttpSession outro = entrar();
        mockMvc.perform(get("/api/produtos/variacoes").session(outro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}