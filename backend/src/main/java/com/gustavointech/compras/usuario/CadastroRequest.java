package com.gustavointech.compras.usuario;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// O que o cliente envia no cadastro
public class CadastroRequest {

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    @NotBlank
    @Size(min = 8, max = 64)
    private String senha;

    // O BCrypt só usa os primeiros 72 BYTES da senha (uma letra acentuada ocupa 2),
    // e senhas maiores podem fazer
    // a codificação falhar com erro 500. Melhor recusar com 400 e uma mensagem
    // clara.
    @AssertTrue(message = "A senha pode ter no máximo 72 bytes (cada letra acentuada ocupa 2).")
    public boolean isSenhaCabeNoHash() {
        return senha == null || senha.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }
}