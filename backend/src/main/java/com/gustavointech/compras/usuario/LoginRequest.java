package com.gustavointech.compras.usuario;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// O que o cliente envia no login
public class LoginRequest {

    @NotBlank
    @Size(max = 255)
    private String email;

    @NotBlank
    @Size(max = 64)
    private String senha;

    // Mesmo limite do cadastro: nenhuma senha válida passa de 72 bytes, e uma maior
    // nem chega ao BCrypt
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