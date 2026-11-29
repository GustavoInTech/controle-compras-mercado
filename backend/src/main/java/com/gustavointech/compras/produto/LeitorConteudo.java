package com.gustavointech.compras.produto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Lê o conteúdo da embalagem no nome ORIGINAL do item ("FILE PEITO SEARA 1kg" -> 1 KG; ADR 0006, decisão 2).
// Java puro, sem Spring, como o leitor de notas: é fácil de testar com os nomes das notas reais.
//
// Usa o nome original, e não o normalizado, porque a normalização troca a vírgula por espaço ("32,5G" viraria "32 5G").
// Só sugere: a leitura erra com nomes de duas medidas ("250ML CHO 15G") e não sabe se "39G" é uma barra ou o total.
final class LeitorConteudo {

    // Um número seguido de uma unidade, como palavra inteira: 1kg, 672G, 200 ML,
    // 1,5L, 20UN.
    // "T2" e "58X70" não contam: o número não pode vir colado numa letra, e a
    // unidade precisa terminar a palavra.
    private static final Pattern MEDIDA = Pattern.compile(
            "(?<![\\p{L}\\d])(\\d+(?:[.,]\\d+)?)\\s*(KGS|KG|GRS|GR|G|ML|LTS|LT|L|UNID|UND|UN)(?![\\p{L}\\d])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    // "C/20" quer dizer "com 20 unidades"
    private static final Pattern COM_QUANTIDADE = Pattern.compile(
            "(?<![\\p{L}\\d])C/(\\d+)(?![\\p{L}\\d])", Pattern.CASE_INSENSITIVE);

    private static final BigDecimal LIMITE = new BigDecimal("100000");

    private LeitorConteudo() {
    }

    // O primeiro conteúdo que aparece no nome, ou vazio quando o nome não traz
    // nenhum
    static Optional<ConteudoLido> ler(String nomeOriginal) {
        if (nomeOriginal == null) {
            return Optional.empty();
        }

        ConteudoLido primeiro = null;
        int posicaoDoPrimeiro = Integer.MAX_VALUE;
        Set<String> distintos = new LinkedHashSet<>();

        Matcher medida = MEDIDA.matcher(nomeOriginal);
        while (medida.find()) {
            BigDecimal quantidade = quantidade(medida.group(1));
            if (quantidade == null) {
                continue;
            }
            String unidade = padronizar(medida.group(2));
            distintos.add(quantidade.toPlainString() + unidade);
            if (medida.start() < posicaoDoPrimeiro) {
                posicaoDoPrimeiro = medida.start();
                primeiro = new ConteudoLido(quantidade, unidade, false);
            }
        }

        Matcher comQuantidade = COM_QUANTIDADE.matcher(nomeOriginal);
        while (comQuantidade.find()) {
            BigDecimal quantidade = quantidade(comQuantidade.group(1));
            if (quantidade == null) {
                continue;
            }
            distintos.add(quantidade.toPlainString() + "UN");
            if (comQuantidade.start() < posicaoDoPrimeiro) {
                posicaoDoPrimeiro = comQuantidade.start();
                primeiro = new ConteudoLido(quantidade, "UN", false);
            }
        }

        if (primeiro == null) {
            return Optional.empty();
        }
        // Mais de uma medida diferente no mesmo nome: avisa o usuário para conferir
        return Optional.of(new ConteudoLido(primeiro.getQuantidade(), primeiro.getUnidade(), distintos.size() > 1));
    }

    // "32,5" e "32.5" viram 32.500; zero e valores absurdos são descartados
    private static BigDecimal quantidade(String texto) {
        try {
            BigDecimal valor = new BigDecimal(texto.replace(',', '.')).setScale(3, RoundingMode.HALF_UP);
            return valor.signum() > 0 && valor.compareTo(LIMITE) < 0 ? valor : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // As variações de escrita viram uma das cinco unidades do banco
    private static String padronizar(String unidade) {
        return switch (unidade.toUpperCase(Locale.ROOT)) {
            case "GR", "GRS" -> "G";
            case "KGS" -> "KG";
            case "LT", "LTS" -> "L";
            case "UND", "UNID" -> "UN";
            default -> unidade.toUpperCase(Locale.ROOT);
        };
    }
}