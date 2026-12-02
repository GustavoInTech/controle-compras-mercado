package com.gustavointech.compras.nota;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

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

import com.gustavointech.compras.leitor.LeitorNfce;
import com.gustavointech.compras.usuario.UsuarioRepository;

// A nota duplicada em todos os caminhos (ADR 0007), de ponta a ponta. @Transactional desfaz tudo ao fim de cada teste.
@SpringBootTest
@Transactional
class NotaDuplicadaTest {

    private static final String CHAVE_ACOUGUE = "33261008710596000125651010000000011000000010";
    private static final String NUMERO_ACOUGUE = "08710596000125|101|1";

    @Autowired
    private WebApplicationContext contexto;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private NotaRepository notas;

    private MockMvc mockMvc;
    private String emailLogado;

    @BeforeEach
    void montar() {
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    private String lerArquivo(String nome) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/notas/" + nome)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    // A nota do computador sem a linha da chave: sobram só o "Número" e a "Série"
    private String semChave(String texto) {
        return texto.replaceAll("Chave de acesso:\\s*[\\d ]+", "");
    }

    // Transforma um texto em um valor JSON (com aspas, \n, \t etc.)
    private static String aspas(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t") + "\"";
    }

    // Cadastra um usuário novo, faz login e devolve a sessão
    private MockHttpSession entrar() throws Exception {
        emailLogado = "teste-" + UUID.randomUUID() + "@teste.com";
        String credenciais = "{\"email\":\"" + emailLogado + "\",\"senha\":\"senha-forte-123\"}";

        mockMvc.perform(post("/api/auth/cadastro").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(credenciais))
                .andExpect(status().isCreated());
        MvcResult login = mockMvc.perform(post("/api/auth/login").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(credenciais))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) login.getRequest().getSession(false);
    }

    private ResultActions salvar(MockHttpSession sessao, String texto, String data) throws Exception {
        String json = "{\"texto\":" + aspas(texto) + (data == null ? "" : ",\"data\":\"" + data + "\"") + "}";
        return mockMvc.perform(post("/api/notas").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions previa(MockHttpSession sessao, String texto) throws Exception {
        return mockMvc.perform(post("/api/notas/previa").with(csrf()).session(sessao)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":" + aspas(texto) + "}"));
    }

    @Test
    void aVersaoComChaveDepoisADoCelularEDuplicada() throws Exception {
        MockHttpSession sessao = entrar();
        salvar(sessao, lerArquivo("acougue-computador.txt"), null).andExpect(status().isCreated());

        // A mesma compra pela página do celular, informando o dia: antes do ADR 0007,
        // isto passava
        salvar(sessao, lerArquivo("acougue-celular.txt"), "2026-10-25")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Nota já registrada"));
    }

    @Test
    void aVersaoDoCelularDepoisADaChaveEDuplicada() throws Exception {
        MockHttpSession sessao = entrar();
        salvar(sessao, lerArquivo("acougue-celular.txt"), "2026-10-25").andExpect(status().isCreated());

        salvar(sessao, lerArquivo("acougue-computador.txt"), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Nota já registrada"));
    }

    @Test
    void aVersaoSemChaveEAVersaoComChaveSaoReconhecidasNosDoisSentidos() throws Exception {
        String comChave = lerArquivo("acougue-computador.txt");

        // Primeiro sem chave (só Número e Série), depois com chave
        MockHttpSession a = entrar();
        salvar(a, semChave(comChave), null).andExpect(status().isCreated());
        salvar(a, comChave, null).andExpect(status().isConflict());

        // Primeiro com chave, depois sem chave
        MockHttpSession b = entrar();
        salvar(b, comChave, null).andExpect(status().isCreated());
        salvar(b, semChave(comChave), null).andExpect(status().isConflict());
    }

    @Test
    void notasDiferentesNaoSaoDuplicadas() throws Exception {
        MockHttpSession sessao = entrar();

        salvar(sessao, lerArquivo("acougue-computador.txt"), null).andExpect(status().isCreated());
        salvar(sessao, lerArquivo("atacadista.txt"), null).andExpect(status().isCreated());
    }

    @Test
    void outroUsuarioPodeRegistrarAMesmaNota() throws Exception {
        MockHttpSession dono = entrar();
        salvar(dono, lerArquivo("acougue-computador.txt"), null).andExpect(status().isCreated());

        MockHttpSession outro = entrar();
        salvar(outro, lerArquivo("acougue-computador.txt"), null).andExpect(status().isCreated());
    }

    @Test
    void guardaOsTresCodigosDaNota() throws Exception {
        MockHttpSession sessao = entrar();
        String texto = lerArquivo("acougue-computador.txt");
        salvar(sessao, texto, null).andExpect(status().isCreated());

        Long idUsuario = usuarios.buscarPorEmail(emailLogado).orElseThrow().getId();
        String impressao = IdentificadorNota.impressaoDigital(new LeitorNfce().ler(texto), LocalDate.of(2026, 10, 25));

        assertTrue(notas.existsByUsuarioIdAndChaveAcesso(idUsuario, CHAVE_ACOUGUE));
        assertTrue(notas.existsByUsuarioIdAndNumeroNota(idUsuario, NUMERO_ACOUGUE));
        assertTrue(notas.existsByUsuarioIdAndImpressaoDigital(idUsuario, impressao));
    }

    @Test
    void aPreviaReconheceANotaPeloNumeroQuandoOTextoNaoTemChave() throws Exception {
        MockHttpSession sessao = entrar();
        String comChave = lerArquivo("acougue-computador.txt");
        salvar(sessao, comChave, null).andExpect(status().isCreated());

        previa(sessao, semChave(comChave))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identificador").value(NUMERO_ACOUGUE))
                .andExpect(jsonPath("$.jaRegistrada").value(true));

        // A versão do celular, sem data e sem chave, continua sem dar para saber na
        // prévia
        previa(sessao, lerArquivo("acougue-celular.txt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jaRegistrada").doesNotExist());
    }
}