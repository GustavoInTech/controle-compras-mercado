package com.gustavointech.compras.nota;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.gustavointech.compras.leitor.ItemLido;
import com.gustavointech.compras.leitor.NotaLida;

// Decide como uma nota é identificada para impedir o registro duplicado (RN06 e ADR 0007).
final class IdentificadorNota {

    private static final Pattern CHAVE_NO_LINK = Pattern.compile("[?&]p=(\\d{44})");

    private IdentificadorNota() {
    }

    // O link do QR Code carrega a chave de 44 dígitos: ...?p=<chave>|2|1|1|<hash>
    static String chaveDoLink(String link) {
        if (link == null) {
            return null;
        }
        Matcher m = CHAVE_NO_LINK.matcher(link);
        return m.find() ? m.group(1) : null;
    }

    // A chave do texto vale mais que a do link; se nenhuma existir, devolve null
    static String chave(NotaLida nota, String link) {
        return nota.getChaveAcesso() != null ? nota.getChaveAcesso() : chaveDoLink(link);
    }

    // CNPJ|série|número, sem zeros à esquerda, para a MESMA nota dar o MESMO código
    // nas duas versões da página:
    // com a chave de 44 dígitos (série nas posições 23 a 25 e número nas 26 a 34)
    // ou só com as linhas "Número" e "Série".
    // Devolve null quando nenhuma das duas existe.
    static String numeroNota(NotaLida nota, String chave) {
        if (chave != null && chave.length() == 44) {
            return chave.substring(6, 20) + "|" + semZeros(chave.substring(22, 25)) + "|"
                    + semZeros(chave.substring(25, 34));
        }
        String cnpj = nota.getMercado().getCnpj();
        if (cnpj != null && nota.getSerie() != null && nota.getNumero() != null) {
            return cnpj + "|" + semZeros(nota.getSerie()) + "|" + semZeros(nota.getNumero());
        }
        return null;
    }

    // Todos os códigos que dá para tirar desta nota. A data só entra se for
    // conhecida (a impressão digital precisa dela).
    static CodigosNota codigos(NotaLida nota, String link, LocalDate data) {
        String chave = chave(nota, link);
        return new CodigosNota(chave, numeroNota(nota, chave), data == null ? null : impressaoDigital(nota, data));
    }

    // 1) a chave de 44 dígitos; 2) CNPJ|série|número; 3) null (aí vale a impressão
    // digital)
    static String de(NotaLida nota, String chave) {
        return chave != null ? chave : numeroNota(nota, null);
    }

    // "Impressão digital" do conteúdo: o mesmo mercado, data, total e itens dão
    // sempre o mesmo código
    // (64 caracteres). Serve quando o texto não traz chave nem número, e para
    // reconhecer a mesma nota
    // copiada de outra versão da página. ATENÇÃO: mudar esta conta faz as notas já
    // guardadas deixarem de bater
    // (e a migração V5 repete esta conta em SQL).
    static String impressaoDigital(NotaLida nota, LocalDate data) {
        StringBuilder base = new StringBuilder();
        base.append(nota.getMercado().getCnpj()).append('|').append(data)
                .append('|').append(numero(nota.getValorAPagar()));
        for (ItemLido item : nota.getItens()) {
            base.append('|').append(item.getCodigo())
                    .append(':').append(item.getNomeNormalizado())
                    .append(':').append(numero(item.getQuantidade()))
                    .append(':').append(numero(item.getTotal()));
        }
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256")
                    .digest(base.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // "001" e "1" são a mesma série: tira os zeros à esquerda (e "000" vira "0")
    private static String semZeros(String digitos) {
        String semZeros = digitos.replaceFirst("^0+", "");
        return semZeros.isEmpty() ? "0" : semZeros;
    }

    // 196.80 e 196.8 são o mesmo número: tira os zeros à direita antes de montar o
    // texto
    private static String numero(BigDecimal valor) {
        return valor == null ? "" : valor.stripTrailingZeros().toPlainString();
    }
}