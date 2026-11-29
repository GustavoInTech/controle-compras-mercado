package com.gustavointech.compras.produto;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

// O conteúdo da embalagem (ADR 0006) de ponta a ponta, com o banco de desenvolvimento (que precisa ter o V4).
// @Transactional desfaz tudo ao fim de cada teste.
@SpringBootTest
@Transactional
class ProdutoConteudoTest {

    private static final String FILE_PEITO = "FILE PEITO SEARA 1KG";

    @Autowired
    private WebApplicationContext contexto;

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

    private void salvarNota(MockHttpSession sessao, String arquivo) throws Exception {
        mockMvc.perform(post("/api/notas").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":" + aspas(lerArquivo(arquivo)) + "}"))
                .andExpect(status().isCreated());
    }

    private String pendentes(MockHttpSession sessao) throws Exception {
        return mockMvc.perform(get("/api/produtos/pendentes").session(sessao))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static long numero(String json, String campo) {
        Matcher m = Pattern.compile("\"" + campo + "\":(\\d+)").matcher(json);
        assertTrue(m.find(), "não achei " + campo + " em: " + json);
        return Long.parseLong(m.group(1));
    }

    // O JSON de criar produto (sem categoria); os campos nulos não vão
    private static String jsonProduto(Long mercadoId, String nomeNormalizado, String quantidade, String unidade) {
        StringBuilder json = new StringBuilder("{\"nome\":\"Filé de peito\"");
        if (mercadoId != null) {
            json.append(",\"mercadoId\":").append(mercadoId);
        }
        if (nomeNormalizado != null) {
            json.append(",\"nomeNormalizado\":").append(aspas(nomeNormalizado));
        }
        if (quantidade != null) {
            json.append(",\"conteudoQuantidade\":").append(quantidade);
        }
        if (unidade != null) {
            json.append(",\"conteudoUnidade\":").append(aspas(unidade));
        }
        return json.append("}").toString();
    }

    private ResultActions criarProduto(MockHttpSession sessao, String json) throws Exception {
        return mockMvc.perform(post("/api/produtos").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // Cria o produto (já com o apelido e o conteúdo, se vierem) e devolve o id dele
    private long criarProdutoOk(MockHttpSession sessao, Long mercadoId, String nome, String quantidade,
            String unidade) throws Exception {
        String corpo = criarProduto(sessao, jsonProduto(mercadoId, nome, quantidade, unidade))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return numero(corpo, "id");
    }

    private ResultActions associar(MockHttpSession sessao, long produtoId, long mercadoId, String nome,
            String quantidade, String unidade) throws Exception {
        StringBuilder json = new StringBuilder("{\"mercadoId\":" + mercadoId + ",\"nomeNormalizado\":" + aspas(nome));
        if (quantidade != null) {
            json.append(",\"conteudoQuantidade\":").append(quantidade);
        }
        if (unidade != null) {
            json.append(",\"conteudoUnidade\":").append(aspas(unidade));
        }
        return mockMvc.perform(post("/api/produtos/" + produtoId + "/apelidos").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json.append("}").toString()));
    }

    @Test
    void sugereOConteudoLendoONomeOriginalDaNota() throws Exception {
        MockHttpSession sessao = entrar();
        salvarNota(sessao, "atacadista.txt");

        mockMvc.perform(get("/api/produtos/pendentes").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'FILE PEITO SEARA 1KG')].sugestaoConteudo.quantidade")
                        .value(1.0))
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'FILE PEITO SEARA 1KG')].sugestaoConteudo.unidade")
                        .value("KG"))
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'FILE PEITO SEARA 1KG')].sugestaoConteudo.ambiguo")
                        .value(false))
                // O nome ORIGINAL tem "32,5G": o normalizado perderia a vírgula
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'C SAZON 32 5G BACON')].sugestaoConteudo.quantidade")
                        .value(32.5))
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'C SAZON 32 5G BACON')].sugestaoConteudo.unidade")
                        .value("G"))
                // Duas medidas no nome: sugere a primeira e marca como ambíguo
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'YOPRO 250ML CHO 15G')].sugestaoConteudo.unidade")
                        .value("ML"))
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'YOPRO 250ML CHO 15G')].sugestaoConteudo.ambiguo")
                        .value(true));
    }

    @Test
    void itemVendidoPorKgNaoGanhaSugestaoDeConteudo() throws Exception {
        MockHttpSession sessao = entrar();
        salvarNota(sessao, "acougue-computador.txt");

        mockMvc.perform(get("/api/produtos/pendentes").session(sessao))
                .andExpect(status().isOk())
                // "Batata kg" é vendido por KG: o preço já é por kg
                .andExpect(
                        jsonPath("$[?(@.nomeNormalizado == 'BATATA KG' && @.sugestaoConteudo == null)].nomeNormalizado")
                                .value("BATATA KG"))
                // O carvão de 3 kg é vendido por unidade: o conteúdo vem do nome
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'CARVA VEGETAL ITOROR 3KG')].sugestaoConteudo.quantidade")
                        .value(3.0))
                .andExpect(jsonPath("$[?(@.nomeNormalizado == 'CARVA VEGETAL ITOROR 3KG')].sugestaoConteudo.unidade")
                        .value("KG"));
    }

    @Test
    void criaProdutoComConteudoEListaOsApelidosComALoja() throws Exception {
        MockHttpSession sessao = entrar();
        salvarNota(sessao, "atacadista.txt");
        long mercadoId = numero(pendentes(sessao), "mercadoId");

        long produtoId = criarProdutoOk(sessao, mercadoId, FILE_PEITO, "1", "KG");

        mockMvc.perform(get("/api/produtos/" + produtoId + "/apelidos").session(sessao))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nomeNormalizado").value(FILE_PEITO))
                .andExpect(jsonPath("$[0].mercado").value("SENDAS DISTRIBUIDORA S/A"))
                .andExpect(jsonPath("$[0].conteudoQuantidade").value(1.0))
                .andExpect(jsonPath("$[0].conteudoUnidade").value("KG"));
    }

    @Test
    void ligarDeNovoCorrigeOConteudoEMantemQuandoOmitido() throws Exception {
        MockHttpSession sessao = entrar();
        salvarNota(sessao, "atacadista.txt");
        long mercadoId = numero(pendentes(sessao), "mercadoId");
        long produtoId = criarProdutoOk(sessao, mercadoId, FILE_PEITO, "1", "KG");

        // Corrige o conteúdo: continua um apelido só
        associar(sessao, produtoId, mercadoId, FILE_PEITO, "500", "G").andExpect(status().isOk());
        mockMvc.perform(get("/api/produtos/" + produtoId + "/apelidos").session(sessao))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].conteudoQuantidade").value(500.0))
                .andExpect(jsonPath("$[0].conteudoUnidade").value("G"));

        // Sem conteúdo no pedido, o que já estava guardado continua
        associar(sessao, produtoId, mercadoId, FILE_PEITO, null, null).andExpect(status().isOk());
        mockMvc.perform(get("/api/produtos/" + produtoId + "/apelidos").session(sessao))
                .andExpect(jsonPath("$[0].conteudoQuantidade").value(500.0))
                .andExpect(jsonPath("$[0].conteudoUnidade").value("G"));
    }

    @Test
    void conteudoIncompletoOuInvalidoDevolve400() throws Exception {
        MockHttpSession sessao = entrar();

        // Só a quantidade, só a unidade, unidade fora da lista, quantidade zero e
        // unidade em minúsculas
        criarProduto(sessao, jsonProduto(1L, FILE_PEITO, "1", null)).andExpect(status().isBadRequest());
        criarProduto(sessao, jsonProduto(1L, FILE_PEITO, null, "KG")).andExpect(status().isBadRequest());
        criarProduto(sessao, jsonProduto(1L, FILE_PEITO, "1", "XX")).andExpect(status().isBadRequest());
        criarProduto(sessao, jsonProduto(1L, FILE_PEITO, "0", "KG")).andExpect(status().isBadRequest());
        criarProduto(sessao, jsonProduto(1L, FILE_PEITO, "1", "kg")).andExpect(status().isBadRequest());
    }

    @Test
    void conteudoSemOApelidoDevolve400() throws Exception {
        MockHttpSession sessao = entrar();

        // O conteúdo é do nome numa loja: sem mercadoId e nomeNormalizado ele não tem
        // onde ficar
        criarProduto(sessao, jsonProduto(null, null, "1", "KG")).andExpect(status().isBadRequest());
    }

    @Test
    void usuarioNaoVeOsApelidosDoProdutoDeOutro() throws Exception {
        MockHttpSession dono = entrar();
        salvarNota(dono, "atacadista.txt");
        long mercadoId = numero(pendentes(dono), "mercadoId");
        long produtoId = criarProdutoOk(dono, mercadoId, FILE_PEITO, "1", "KG");

        MockHttpSession intruso = entrar();

        mockMvc.perform(get("/api/produtos/" + produtoId + "/apelidos").session(intruso))
                .andExpect(status().isNotFound());
    }
}