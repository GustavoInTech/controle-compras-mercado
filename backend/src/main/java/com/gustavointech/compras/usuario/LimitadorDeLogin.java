package com.gustavointech.compras.usuario;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Limita as tentativas ERRADAS de login (ADR 0008), para impedir que alguém fique testando senhas.
// Janela deslizante, na memória, com dois contadores independentes:
//  - o PAR (endereço + e-mail): poucas falhas. Quem erra a senha de alguém a partir do seu endereço é barrado,
//    mas a dona da conta, de outro endereço, continua entrando (ninguém tranca a conta de ninguém de fora);
//  - o ENDEREÇO sozinho: mais falhas. Barra quem testa muitos e-mails diferentes.
// Os números ficam no application.properties (compras.login.*). Os contadores não vão para o banco: reiniciar o
// servidor zera tudo, e com mais de um servidor cada um conta separado (ver o ADR).
@Component
public class LimitadorDeLogin {

    // Acima disto de chaves guardadas, antes de registrar uma falha nova, varre as
    // que já venceram
    private static final int LIMITE_PARA_VARRER = 10_000;

    private final int maxFalhasPorEmail;
    private final int maxFalhasPorEndereco;
    private final Duration janela;
    private final Clock relogio;

    // chave -> instantes das falhas que ainda estão na janela (da mais antiga para
    // a mais nova)
    private final Map<String, Deque<Instant>> falhas = new HashMap<>();

    @Autowired
    public LimitadorDeLogin(@Value("${compras.login.max-falhas-por-email:5}") int maxFalhasPorEmail,
            @Value("${compras.login.max-falhas-por-ip:50}") int maxFalhasPorEndereco,
            @Value("${compras.login.janela-minutos:15}") long janelaEmMinutos) {
        this(maxFalhasPorEmail, maxFalhasPorEndereco, Duration.ofMinutes(janelaEmMinutos), Clock.systemUTC());
    }

    // O relógio entra pela porta dos fundos para os testes poderem "avançar o
    // tempo"
    LimitadorDeLogin(int maxFalhasPorEmail, int maxFalhasPorEndereco, Duration janela, Clock relogio) {
        this.maxFalhasPorEmail = maxFalhasPorEmail;
        this.maxFalhasPorEndereco = maxFalhasPorEndereco;
        this.janela = janela;
        this.relogio = relogio;
    }

    // Chamado ANTES de conferir a senha: quem já errou demais espera, mesmo que
    // agora acerte.
    // Assim a resposta não ajuda a descobrir se a senha estava certa.
    public synchronized void verificar(String endereco, String email) {
        Instant agora = relogio.instant();
        long espera = Math.max(
                esperaPara(chaveEndereco(endereco), maxFalhasPorEndereco, agora),
                esperaPara(chavePar(endereco, email), maxFalhasPorEmail, agora));
        if (espera > 0) {
            throw new MuitasTentativasException(espera);
        }
    }

    // Chamado quando o e-mail ou a senha estavam errados. Tentativas bloqueadas nem
    // chegam aqui (não alongam o bloqueio).
    public synchronized void registrarFalha(String endereco, String email) {
        Instant agora = relogio.instant();
        if (falhas.size() > LIMITE_PARA_VARRER) {
            varrerVencidas(agora);
        }
        registrar(chaveEndereco(endereco), agora);
        registrar(chavePar(endereco, email), agora);
    }

    // Entrou: o e-mail volta a ter todas as tentativas neste endereço (o contador
    // do endereço continua)
    public synchronized void registrarSucesso(String endereco, String email) {
        falhas.remove(chavePar(endereco, email));
    }

    // Só para os testes
    synchronized int tamanho() {
        return falhas.size();
    }

    // Quantos segundos faltam para abrir uma vaga (0 se não está bloqueado)
    private long esperaPara(String chave, int maximo, Instant agora) {
        Deque<Instant> lista = falhas.get(chave);
        if (lista == null) {
            return 0;
        }
        descartarVencidas(lista, agora);
        if (lista.isEmpty()) {
            falhas.remove(chave);
            return 0;
        }
        if (lista.size() < maximo) {
            return 0;
        }
        // Para abrir uma vaga precisam sair da janela (tamanho - máximo + 1) falhas: a
        // última delas é esta
        int posicao = lista.size() - maximo;
        Instant quemLibera = null;
        int i = 0;
        for (Instant falha : lista) {
            if (i++ == posicao) {
                quemLibera = falha;
                break;
            }
        }
        long milissegundos = Duration.between(agora, quemLibera.plus(janela)).toMillis();
        return Math.max(1, (milissegundos + 999) / 1000); // arredonda para cima
    }

    private void registrar(String chave, Instant agora) {
        Deque<Instant> lista = falhas.computeIfAbsent(chave, k -> new ArrayDeque<>());
        descartarVencidas(lista, agora);
        lista.addLast(agora);
    }

    // Tira do começo da fila as falhas que já saíram da janela
    private void descartarVencidas(Deque<Instant> lista, Instant agora) {
        Instant limite = agora.minus(janela);
        while (!lista.isEmpty() && !lista.peekFirst().isAfter(limite)) {
            lista.removeFirst();
        }
    }

    private void varrerVencidas(Instant agora) {
        Iterator<Map.Entry<String, Deque<Instant>>> it = falhas.entrySet().iterator();
        while (it.hasNext()) {
            Deque<Instant> lista = it.next().getValue();
            descartarVencidas(lista, agora);
            if (lista.isEmpty()) {
                it.remove();
            }
        }
    }

    private static String chaveEndereco(String endereco) {
        return "ip:" + (endereco == null ? "desconhecido" : endereco);
    }

    // O e-mail é normalizado (sem espaços nas pontas e em minúsculas) para "A@x.com
    // " e "a@x.com" contarem juntos
    private static String chavePar(String endereco, String email) {
        String emailNormalizado = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        return "par:" + (endereco == null ? "desconhecido" : endereco) + "|" + emailNormalizado;
    }
}