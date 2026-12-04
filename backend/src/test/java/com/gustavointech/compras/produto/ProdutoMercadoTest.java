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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

// Segurança: a loja é um dado compartilhado, mas um usuário só pode usar as lojas onde ele mesmo tem nota
@SpringBootTest
@Transactional
class ProdutoMercadoTest {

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

    private static String aspas(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }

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

    // O usuário salva a nota do açougue e devolve o id da loja, tirado da lista de
    // itens para revisar
    private long salvarNotaEPegarALoja(MockHttpSession sessao) throws Exception {
        mockMvc.perform(post("/api/notas").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"texto\":" + aspas(lerArquivo("acougue-computador.txt")) + "}"))
                .andExpect(status().isCreated());
        String pendentes = mockMvc.perform(get("/api/produtos/pendentes").session(sessao))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("\"mercadoId\":(\\d+)").matcher(pendentes);
        assertTrue(m.find());
        return Long.parseLong(m.group(1));
    }

    private String produtoComApelido(long mercadoId) {
        return "{\"nome\":\"Batata\",\"mercadoId\":" + mercadoId + ",\"nomeNormalizado\":\"BATATA KG\"}";
    }

    @Test
    void quemTemNotaNaLojaPodeLigarUmNomeAEla() throws Exception {
        MockHttpSession dono = entrar();
        long mercadoId = salvarNotaEPegarALoja(dono);

        mockMvc.perform(post("/api/produtos").with(csrf()).session(dono)
                .contentType(MediaType.APPLICATION_JSON).content(produtoComApelido(mercadoId)))
                .andExpect(status().isCreated());
    }

    @Test
    void quemNaoTemNotaNaLojaNaoConsegueUsalaMesmoSabendoOId() throws Exception {
        MockHttpSession dono = entrar();
        long mercadoDoDono = salvarNotaEPegarALoja(dono);

        MockHttpSession intruso = entrar();
        mockMvc.perform(post("/api/produtos").with(csrf()).session(intruso)
                .contentType(MediaType.APPLICATION_JSON).content(produtoComApelido(mercadoDoDono)))
                .andExpect(status().is(422));

        // E nada foi criado
        mockMvc.perform(get("/api/produtos").session(intruso))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}