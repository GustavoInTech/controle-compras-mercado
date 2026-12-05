package com.gustavointech.compras.usuario;

// O login foi bloqueado por excesso de tentativas erradas (ADR 0008). Vira resposta 429 com o cabeçalho Retry-After.
public class MuitasTentativasException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final long segundosParaTentarDeNovo;

    public MuitasTentativasException(long segundosParaTentarDeNovo) {
        super(montarMensagem(segundosParaTentarDeNovo));
        this.segundosParaTentarDeNovo = segundosParaTentarDeNovo;
    }

    public long getSegundosParaTentarDeNovo() {
        return segundosParaTentarDeNovo;
    }

    private static String montarMensagem(long segundos) {
        long minutos = (segundos + 59) / 60; // arredonda para cima: nunca promete menos do que falta
        return "Muitas tentativas de login. Tente novamente em " + minutos + (minutos == 1 ? " minuto." : " minutos.");
    }
}