package com.gustavointech.compras.usuario;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class AutenticacaoService {

    private final AuthenticationManager authenticationManager;
    private final LimitadorDeLogin limitador;
    // Guarda "quem está logado" na sessão do servidor
    private final SecurityContextRepository repositorio = new HttpSessionSecurityContextRepository();

    public AutenticacaoService(AuthenticationManager authenticationManager, LimitadorDeLogin limitador) {
        this.authenticationManager = authenticationManager;
        this.limitador = limitador;
    }

    public UsuarioResponse entrar(String email, String senha,
            HttpServletRequest request, HttpServletResponse response) {
        String emailSemEspacos = email.strip();
        String endereco = request.getRemoteAddr();

        // Antes de conferir a senha: quem já errou demais espera (429), mesmo que agora
        // acerte (ADR 0008)
        limitador.verificar(endereco, emailSemEspacos);

        Authentication autenticado;
        try {
            // Lança AuthenticationException se o e-mail não existir ou a senha estiver
            // errada
            autenticado = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(emailSemEspacos, senha));
        } catch (AuthenticationException e) {
            limitador.registrarFalha(endereco, emailSemEspacos);
            throw e;
        }
        limitador.registrarSucesso(endereco, emailSemEspacos);

        // Evita "fixação de sessão": se já havia uma sessão antes do login, troca o
        // identificador dela
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticado);
        SecurityContextHolder.setContext(contexto);
        repositorio.saveContext(contexto, request, response);

        UsuarioDetalhes principal = (UsuarioDetalhes) autenticado.getPrincipal();
        return new UsuarioResponse(principal.getId(), principal.getUsername());
    }
}