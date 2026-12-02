package com.gustavointech.compras.preco;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gustavointech.compras.usuario.UsuarioDetalhes;

@RestController
@RequestMapping("/api/produtos")
public class PrecoController {

    private final PrecoService precos;

    public PrecoController(PrecoService precos) {
        this.precos = precos;
    }

    // O histórico de preços e a comparação entre lojas. "referencia" (AAAA-MM-DD,
    // padrão: hoje) mede a idade dos preços.
    @GetMapping("/{id}/precos")
    public PrecosProdutoResponse precos(@PathVariable("id") Long id,
            @RequestParam(name = "referencia", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate referencia,
            @AuthenticationPrincipal UsuarioDetalhes usuario) {
        return precos.precosDoProduto(usuario.getId(), id, referencia);
    }

    // Os produtos que mudaram de preço, por loja, da maior variação para a menor
    // (RF15)
    @GetMapping("/variacoes")
    public List<VariacaoPrecoResponse> variacoes(@AuthenticationPrincipal UsuarioDetalhes usuario) {
        return precos.variacoes(usuario.getId());
    }
}