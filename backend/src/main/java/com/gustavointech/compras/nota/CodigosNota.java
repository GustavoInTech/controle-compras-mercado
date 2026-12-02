package com.gustavointech.compras.nota;

// Os jeitos de reconhecer uma nota (ADR 0007). Qualquer um que exista serve para dizer que a nota já foi registrada.
//  - chave: os 44 dígitos (do texto ou do link do QR Code);
//  - numeroNota: CNPJ|série|número, sem zeros à esquerda (vem da chave, ou das linhas "Número" e "Série");
//  - impressaoDigital: o resumo do conteúdo (precisa da data da compra).
final class CodigosNota {

    private final String chave;
    private final String numeroNota;
    private final String impressaoDigital;

    CodigosNota(String chave, String numeroNota, String impressaoDigital) {
        this.chave = chave;
        this.numeroNota = numeroNota;
        this.impressaoDigital = impressaoDigital;
    }

    String getChave() {
        return chave;
    }

    String getNumeroNota() {
        return numeroNota;
    }

    String getImpressaoDigital() {
        return impressaoDigital;
    }

    // O código principal, guardado na coluna "identificador": a chave; senão o
    // número da nota; senão a impressão digital
    String getIdentificador() {
        if (chave != null) {
            return chave;
        }
        return numeroNota != null ? numeroNota : impressaoDigital;
    }
}