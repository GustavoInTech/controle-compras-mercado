package com.gustavointech.compras.usuario;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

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

// O limite de tentativas de login (ADR 0008) passando pela segurança de verdade, com os valores padrão
// (5 erros por e-mail em cada endereço). Cada teste usa um endereço só dele, para não bloquear os outros testes.
@SpringBootTest
@Transactional
class LoginLimiteTest {

    private static final String SENHA = "senha-forte-123";

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mockMvc;

    @BeforeEach
    void montar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private static String novoEndereco() {
        ThreadLocalRandom sorteio = ThreadLocalRandom.current();
        return "10." + sorteio.nextInt(1, 250) + "." + sorteio.nextInt(1, 250) + "." + sorteio.nextInt(1, 250);
    }

    private String cadastrar() throws Exception {
        String email = "teste-" + UUID.randomUUID() + "@teste.com";
        mockMvc.perform(post("/api/auth/cadastro").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + SENHA + "\"}"))
                .andExpect(status().isCreated());
        return email;
    }

    private ResultActions entrar(String endereco, String email, String senha) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(csrf())
                .with(requisicao -> {
                    requisicao.setRemoteAddr(endereco);
                    return requisicao;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"));
    }

    @Test
    void depoisDeCincoErrosOLoginFicaBloqueadoMesmoComASenhaCerta() throws Exception {
        String email = cadastrar();
        String endereco = novoEndereco();

        for (int i = 0; i < 5; i++) {
            entrar(endereco, email, "senha-errada-" + i).andExpect(status().isUnauthorized());
        }

        entrar(endereco, email, SENHA)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.title").value("Muitas tentativas"));
    }

    @Test
    void aDonaDaContaEntraDeOutroEnderecoMesmoComOEmailBloqueadoParaOAtacante() throws Exception {
        String email = cadastrar();
        String enderecoDoAtacante = novoEndereco();

        for (int i = 0; i < 5; i++) {
            entrar(enderecoDoAtacante, email, "chute-" + i).andExpect(status().isUnauthorized());
        }
        entrar(enderecoDoAtacante, email, SENHA).andExpect(status().isTooManyRequests());

        entrar(novoEndereco(), email, SENHA).andExpect(status().isOk());
    }

    @Test
    void oAcertoZeraAContagemDeErros() throws Exception {
        String email = cadastrar();
        String endereco = novoEndereco();

        for (int i = 0; i < 4; i++) {
            entrar(endereco, email, "errada-" + i).andExpect(status().isUnauthorized());
        }
        entrar(endereco, email, SENHA).andExpect(status().isOk());

        // Sem o acerto no meio já estaria bloqueado: eram 4 erros e mais 4 seriam 8
        for (int i = 0; i < 4; i++) {
            entrar(endereco, email, "errada-de-novo-" + i).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void oBloqueioNaoRevelaSeOEmailTemConta() throws Exception {
        String emailQueNaoExiste = "nao-existe-" + UUID.randomUUID() + "@teste.com";
        String endereco = novoEndereco();

        for (int i = 0; i < 5; i++) {
            entrar(endereco, emailQueNaoExiste, "qualquer-" + i).andExpect(status().isUnauthorized());
        }

        // Conta que não existe é bloqueada do mesmo jeito: o limite não entrega quais
        // e-mails têm conta
        entrar(endereco, emailQueNaoExiste, "qualquer-outra").andExpect(status().isTooManyRequests());
    }
}