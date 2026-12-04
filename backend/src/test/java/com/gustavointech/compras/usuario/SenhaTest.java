package com.gustavointech.compras.usuario;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

// O BCrypt só considera 72 bytes: senha maior é recusada com 400 (e não vira erro 500).
// Cada "ç" ocupa 2 bytes: 36 delas são exatamente 72 bytes, e 37 já passam do limite.
@SpringBootTest
@Transactional
class SenhaTest {

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void montar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private ResultActions enviar(String rota, String email, String senha) throws Exception {
        return mockMvc.perform(post(rota).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"));
    }

    private static String novoEmail() {
        return "teste-" + UUID.randomUUID() + "@teste.com";
    }

    @Test
    void cadastroComMaisDe72BytesDevolve400() throws Exception {
        enviar("/api/auth/cadastro", novoEmail(), "ç".repeat(37))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.senhaCabeNoHash").exists());
    }

    @Test
    void loginComMaisDe72BytesDevolve400() throws Exception {
        enviar("/api/auth/login", novoEmail(), "ç".repeat(37))
                .andExpect(status().isBadRequest());
    }

    @Test
    void senhaComExatamente72BytesFunciona() throws Exception {
        String email = novoEmail();
        String senha = "ç".repeat(36);

        enviar("/api/auth/cadastro", email, senha).andExpect(status().isCreated());
        enviar("/api/auth/login", email, senha).andExpect(status().isOk());
    }
}