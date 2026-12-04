package com.gustavointech.compras.usuario;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

// Segurança: toda rota da API, descoberta automaticamente, exige login, exceto as três abertas de propósito.
// Quem criar uma rota nova e esquecer a proteção faz este teste falhar.
@SpringBootTest
class RotasProtegidasTest {

    private static final Set<String> ABERTAS = Set.of("/api/saude", "/api/auth/cadastro", "/api/auth/login");

    @Autowired
    private WebApplicationContext contexto;

    @Test
    void todaRotaDaApiExigeLoginExcetoAsAbertas() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        RequestMappingHandlerMapping mapeamento = contexto.getBean("requestMappingHandlerMapping",
                RequestMappingHandlerMapping.class);

        int verificadas = 0;
        List<String> semProtecao = new ArrayList<>();
        for (RequestMappingInfo info : mapeamento.getHandlerMethods().keySet()) {
            Set<RequestMethod> metodos = info.getMethodsCondition().getMethods();
            for (String caminho : info.getPathPatternsCondition().getPatternValues()) {
                if (!caminho.startsWith("/api/") || ABERTAS.contains(caminho)) {
                    continue;
                }
                String url = caminho.replaceAll("\\{[^}]+}", "1");
                for (RequestMethod metodo : metodos.isEmpty() ? Set.of(RequestMethod.GET) : metodos) {
                    int status = mockMvc.perform(request(HttpMethod.valueOf(metodo.name()), url).with(csrf()))
                            .andReturn().getResponse().getStatus();
                    verificadas++;
                    if (status != 401) {
                        semProtecao.add(metodo + " " + url + " -> " + status);
                    }
                }
            }
        }

        // Garante que o teste realmente olhou as rotas (hoje são 21), e não passou
        // "vazio"
        assertTrue(verificadas >= 20, "Poucas rotas encontradas: " + verificadas);
        assertTrue(semProtecao.isEmpty(), "Rotas que NÃO exigem login: " + semProtecao);
    }
}