// Teste de ponta a ponta contra o servidor de verdade (nada é simulado): usa o banco de desenvolvimento,
// o login com cookie e proteção CSRF, as suas notas de teste e o isolamento entre dois usuários.
//
// Como usar: o servidor precisa estar rodando em outro terminal (na pasta backend: mvnw spring-boot:run).
// Aí, na raiz do repositório:
//   node scripts/teste-ponta-a-ponta.mjs
// Para outro endereço (no cmd do Windows):   set API_URL=http://127.0.0.1:9090
//
// Ele cria dois usuários de teste e, no fim, exclui os dois (o que também testa a exclusão da conta).
// As notas usadas são as mesmas dos testes automatizados: backend/src/test/resources/notas.

import { readFileSync } from 'node:fs';
import { randomUUID } from 'node:crypto';

const BASE = process.env.API_URL ?? 'http://127.0.0.1:8080';
const PASTA_NOTAS = new URL('../backend/src/test/resources/notas/', import.meta.url);

let oks = 0;
let falhas = 0;

function secao(titulo) {
  console.log(`\n${titulo}`);
}

function confere(descricao, condicao, detalhe = '') {
  if (condicao) {
    oks++;
    console.log(`  ok      ${descricao}`);
  } else {
    falhas++;
    console.log(`  FALHOU  ${descricao}${detalhe ? `  (${detalhe})` : ''}`);
  }
  return Boolean(condicao);
}

// Para o roteiro quando o resto depende deste passo (sem o cadastro, por exemplo, não há o que testar)
function exige(descricao, condicao, detalhe = '') {
  if (!confere(descricao, condicao, detalhe)) {
    throw new Error(`o passo "${descricao}" falhou, e o resto do roteiro depende dele`);
  }
}

const perto = (valor, esperado) => typeof valor === 'number' && Math.abs(valor - esperado) < 0.005;
const lerNota = (arquivo) => readFileSync(new URL(arquivo, PASTA_NOTAS), 'utf8').replace(/\r\n/g, '\n');
const resumo = (r) => `status ${r.status}: ${r.texto.slice(0, 160)}`;

// Um "navegador": guarda os cookies (sessão e token CSRF) e manda o token no cabeçalho, como o frontend vai fazer
class Cliente {
  constructor(nome) {
    this.email = `e2e-${nome}-${randomUUID().slice(0, 8)}@teste.com`;
    this.senha = `senha-${randomUUID().slice(0, 12)}`;
    this.cookies = new Map();
  }

  async chamar(metodo, caminho, corpo, { semCsrf = false } = {}) {
    const cabecalhos = { Accept: 'application/json' };
    if (this.cookies.size > 0) {
      cabecalhos.Cookie = [...this.cookies].map(([nome, valor]) => `${nome}=${valor}`).join('; ');
    }
    const token = this.cookies.get('XSRF-TOKEN');
    if (metodo !== 'GET' && token && !semCsrf) {
      cabecalhos['X-XSRF-TOKEN'] = token;
    }
    let body;
    if (corpo !== undefined) {
      cabecalhos['Content-Type'] = 'application/json';
      body = JSON.stringify(corpo);
    }

    const resposta = await fetch(BASE + caminho, { method: metodo, headers: cabecalhos, body, redirect: 'manual' });
    this.guardarCookies(resposta);

    const texto = await resposta.text();
    let json = null;
    try {
      json = texto ? JSON.parse(texto) : null;
    } catch {
      json = null;
    }
    return { status: resposta.status, json, texto };
  }

  // O servidor troca o cookie de sessão e o token CSRF no login e apaga a sessão no logout
  guardarCookies(resposta) {
    for (const linha of resposta.headers.getSetCookie()) {
      const [par] = linha.split(';');
      const igual = par.indexOf('=');
      const nome = par.slice(0, igual).trim();
      const valor = par.slice(igual + 1).trim();
      if (valor === '' || /max-age=0/i.test(linha) || /expires=[^;]*1970/i.test(linha)) {
        this.cookies.delete(nome);
      } else {
        this.cookies.set(nome, valor);
      }
    }
  }
}

async function cadastrarEEntrar(cliente, rotulo) {
  let r = await cliente.chamar('POST', '/api/auth/cadastro', { email: cliente.email, senha: cliente.senha });
  exige(`${rotulo}: cadastro responde 201`, r.status === 201, resumo(r));
  r = await cliente.chamar('POST', '/api/auth/login', { email: cliente.email, senha: cliente.senha });
  exige(`${rotulo}: login responde 200`, r.status === 200, resumo(r));
}

async function roteiro(a, b) {
  const acougue = lerNota('acougue-computador.txt');
  const celular = lerNota('acougue-celular.txt');
  const atacadista = lerNota('atacadista.txt');
  const acougueSemChave = acougue.replace(/Chave de acesso:\s*[\d ]+/, '');

  secao(`1. O servidor está no ar? (${BASE})`);
  let r = await a.chamar('GET', '/api/saude');
  exige('GET /api/saude responde 200', r.status === 200, resumo(r));
  confere('o servidor entregou o cookie de proteção CSRF', a.cookies.has('XSRF-TOKEN'));
  await b.chamar('GET', '/api/saude');

  secao('2. Sem login, nada é entregue');
  r = await a.chamar('GET', '/api/produtos');
  confere('GET /api/produtos sem login: 401', r.status === 401, resumo(r));
  r = await a.chamar('GET', '/api/relatorios/mes');
  confere('GET /api/relatorios/mes sem login: 401', r.status === 401, resumo(r));
  r = await a.chamar('POST', '/api/auth/login', { email: a.email, senha: a.senha }, { semCsrf: true });
  confere('POST sem o cabeçalho CSRF: 403', r.status === 403, resumo(r));

  secao('3. Cadastro e login');
  r = await a.chamar('POST', '/api/auth/cadastro', { email: a.email, senha: a.senha });
  exige('cadastro responde 201', r.status === 201, resumo(r));
  r = await a.chamar('POST', '/api/auth/login', { email: a.email, senha: 'senha-errada-123' });
  confere('login com senha errada: 401', r.status === 401, resumo(r));
  r = await a.chamar('POST', '/api/auth/login', { email: a.email, senha: a.senha });
  exige('login com a senha certa: 200', r.status === 200, resumo(r));
  confere('o login entregou o cookie de sessão', a.cookies.has('JSESSIONID'));
  r = await a.chamar('GET', '/api/auth/eu');
  confere('GET /api/auth/eu devolve o e-mail de quem entrou', r.status === 200 && r.json?.email === a.email, resumo(r));

  secao('4. Registrar notas');
  r = await a.chamar('POST', '/api/notas/previa', { texto: acougue });
  confere('prévia da nota do açougue: 200', r.status === 200, resumo(r));
  confere('a prévia diz que a nota confere e ainda não foi registrada',
    r.json?.conferida === true && r.json?.jaRegistrada === false, resumo(r));
  confere('valor a pagar lido: 196,80', perto(r.json?.valorAPagar, 196.8), `valorAPagar=${r.json?.valorAPagar}`);
  r = await a.chamar('POST', '/api/notas', { texto: acougue });
  exige('salvar a nota do açougue: 201', r.status === 201, resumo(r));
  r = await a.chamar('POST', '/api/notas', { texto: acougue });
  confere('salvar a MESMA nota de novo: 409', r.status === 409, resumo(r));
  r = await a.chamar('POST', '/api/notas', { texto: celular, data: '2026-10-25' });
  confere('a mesma compra pela versão do celular: 409 (ADR 0007)', r.status === 409, resumo(r));
  r = await a.chamar('POST', '/api/notas/previa', { texto: acougueSemChave });
  confere('a prévia reconhece a nota mesmo sem a linha da chave', r.json?.jaRegistrada === true, resumo(r));
  r = await a.chamar('POST', '/api/notas', { texto: atacadista });
  exige('salvar a nota do atacadista: 201', r.status === 201, resumo(r));
  r = await a.chamar('GET', '/api/notas?ano=2026&mes=10');
  exige('o histórico de outubro/2026 tem as 2 notas', r.status === 200 && Array.isArray(r.json) && r.json.length === 2, resumo(r));
  const notaId = r.json[0].id;

  secao('5. Revisar produtos: sugestões e ligação');
  r = await a.chamar('GET', '/api/produtos/pendentes');
  exige('lista de itens para revisar: 200 e não vazia', r.status === 200 && Array.isArray(r.json) && r.json.length > 0, resumo(r));
  const achar = (lista, nome) => lista.find((item) => item.nomeNormalizado === nome);
  const batata = achar(r.json, 'BATATA KG');
  const leite = achar(r.json, 'LTE INT PIRAC 1L C T');
  const filePeito = achar(r.json, 'FILE PEITO SEARA 1KG');
  exige('os itens esperados estão na lista (BATATA KG, LTE INT PIRAC 1L C T, FILE PEITO SEARA 1KG)',
    batata && leite && filePeito);
  confere('BATATA KG: categoria sugerida Hortifruti', batata.sugestaoCategoria?.nome === 'Hortifruti');
  confere('LTE INT PIRAC 1L C T: categoria sugerida Laticínios', leite.sugestaoCategoria?.nome === 'Laticínios');
  confere('FILE PEITO SEARA 1KG: conteúdo sugerido 1 KG',
    filePeito.sugestaoConteudo?.unidade === 'KG' && perto(filePeito.sugestaoConteudo?.quantidade, 1));
  const quantosPendentes = r.json.length;

  r = await a.chamar('POST', '/api/produtos', {
    nome: 'Batata',
    categoriaId: batata.sugestaoCategoria.categoriaId,
    mercadoId: batata.mercadoId,
    nomeNormalizado: 'BATATA KG',
  });
  exige('criar o produto Batata já ligando o nome: 201', r.status === 201, resumo(r));
  const batataId = r.json.id;
  r = await a.chamar('POST', '/api/produtos', {
    nome: 'Filé de peito',
    mercadoId: filePeito.mercadoId,
    nomeNormalizado: 'FILE PEITO SEARA 1KG',
    conteudoQuantidade: 1,
    conteudoUnidade: 'KG',
  });
  exige('criar o Filé de peito com o conteúdo da embalagem: 201', r.status === 201, resumo(r));
  const filePeitoId = r.json.id;
  r = await a.chamar('GET', '/api/produtos/pendentes');
  confere('os dois nomes saíram da lista para revisar',
    r.json?.length === quantosPendentes - 2 && !achar(r.json, 'BATATA KG'), `restaram ${r.json?.length}`);
  r = await a.chamar('GET', `/api/produtos/${filePeitoId}/apelidos`);
  confere('o conteúdo da embalagem ficou guardado (1 KG)',
    r.json?.[0]?.conteudoUnidade === 'KG' && perto(r.json?.[0]?.conteudoQuantidade, 1), resumo(r));

  secao('6. Dashboard do mês');
  r = await a.chamar('GET', '/api/relatorios/mes?ano=2026&mes=10');
  exige('GET /api/relatorios/mes: 200', r.status === 200 && r.json, resumo(r));
  const mes = r.json;
  confere('gasto do mês = valor pago das 2 notas (196,80 + 573,40)',
    perto(mes.gastoTotal, 770.2) && mes.quantidadeNotas === 2, `gastoTotal=${mes.gastoTotal}`);
  confere('descontos do mês: 16,51', perto(mes.descontos, 16.51), `descontos=${mes.descontos}`);
  confere('a conta fecha: valor dos itens - descontos = gasto do mês',
    perto(mes.valorDosItens - mes.descontos, mes.gastoTotal), `${mes.valorDosItens} - ${mes.descontos} != ${mes.gastoTotal}`);
  confere('Hortifruti aparece com a batata (4,92)',
    perto(mes.porCategoria?.find((c) => c.categoria === 'Hortifruti')?.gasto, 4.92));
  confere('o que ainda não foi revisado aparece como "Sem categoria"',
    mes.porCategoria?.some((c) => c.categoria === 'Sem categoria'));
  confere('ainda sem meta mensal', mes.meta == null);
  r = await a.chamar('PUT', '/api/usuario/meta', { valor: 1000 });
  confere('definir a meta de R$ 1.000: 200', r.status === 200, resumo(r));
  r = await a.chamar('GET', '/api/relatorios/mes?ano=2026&mes=10');
  confere('meta: 77,0% usada, sem estourar',
    perto(r.json?.meta?.percentualUsado, 77) && r.json?.meta?.ultrapassada === false, JSON.stringify(r.json?.meta));

  secao('7. Preços');
  r = await a.chamar('GET', `/api/produtos/${batataId}/precos?referencia=2026-11-01`);
  confere('Batata: preço por KG de R$ 6,99',
    r.status === 200 && r.json?.unidadeDePreco === 'KG' && perto(r.json?.porMercado?.[0]?.preco, 6.99), resumo(r));
  r = await a.chamar('GET', `/api/produtos/${filePeitoId}/precos?referencia=2026-11-01`);
  confere('Filé de peito: preço por KG, numa loja só',
    r.json?.unidadeDePreco === 'KG' && r.json?.porMercado?.length === 1 && r.json?.porMercado?.[0]?.maisBarato === true, resumo(r));
  r = await a.chamar('GET', '/api/produtos/variacoes');
  confere('variações de preço: 200 e uma lista (com uma compra por loja, ela vem vazia)',
    r.status === 200 && Array.isArray(r.json), resumo(r));

  secao('8. Um usuário não enxerga os dados de outro');
  await cadastrarEEntrar(b, 'usuário B');
  r = await b.chamar('GET', '/api/produtos');
  confere('B não vê os produtos de A', r.status === 200 && Array.isArray(r.json) && r.json.length === 0, resumo(r));
  r = await b.chamar('GET', '/api/produtos/pendentes');
  confere('B não vê os itens para revisar de A', r.status === 200 && Array.isArray(r.json) && r.json.length === 0, resumo(r));
  r = await b.chamar('GET', `/api/produtos/${batataId}/precos`);
  confere('preços do produto de A: 404 para B', r.status === 404, resumo(r));
  r = await b.chamar('GET', `/api/notas/${notaId}`);
  confere('nota de A: 404 para B', r.status === 404, resumo(r));
  r = await b.chamar('DELETE', `/api/notas/${notaId}`);
  confere('apagar a nota de A: 404 para B', r.status === 404, resumo(r));
  r = await b.chamar('POST', '/api/produtos', { nome: 'Intruso', mercadoId: batata.mercadoId, nomeNormalizado: 'BATATA KG' });
  confere('B não usa uma loja onde não tem nota: 422', r.status === 422, resumo(r));
  r = await b.chamar('GET', '/api/relatorios/mes?ano=2026&mes=10');
  confere('o dashboard de B está zerado', r.status === 200 && perto(r.json?.gastoTotal, 0), resumo(r));

  secao('9. Exclusão da conta');
  r = await a.chamar('POST', '/api/usuario/excluir', { senha: 'senha-errada-123' });
  confere('excluir a conta com a senha errada: 403', r.status === 403, resumo(r));
  r = await a.chamar('POST', '/api/usuario/excluir', { senha: a.senha });
  confere('excluir a conta com a senha certa: 204', r.status === 204, resumo(r));
  r = await a.chamar('GET', '/api/auth/eu');
  confere('depois de excluída, a sessão não vale mais: 401', r.status === 401, resumo(r));
  r = await a.chamar('POST', '/api/auth/login', { email: a.email, senha: a.senha });
  confere('depois de excluída, o login não funciona mais: 401', r.status === 401, resumo(r));
  r = await b.chamar('GET', '/api/auth/eu');
  confere('a conta de B continua funcionando', r.status === 200, resumo(r));
  r = await b.chamar('POST', '/api/usuario/excluir', { senha: b.senha });
  confere('excluir a conta de B (limpeza): 204', r.status === 204, resumo(r));
}

// Se o roteiro parar no meio, tenta apagar o que ele criou, para não deixar usuários de teste no banco
async function limpar(cliente) {
  try {
    const eu = await cliente.chamar('GET', '/api/auth/eu');
    if (eu.status === 200) {
      await cliente.chamar('POST', '/api/usuario/excluir', { senha: cliente.senha });
    }
  } catch {
    // melhor esforço: não esconde o erro de verdade
  }
}

async function principal() {
  const a = new Cliente('a');
  const b = new Cliente('b');
  try {
    await roteiro(a, b);
  } catch (erro) {
    falhas++;
    if (erro instanceof TypeError) {
      console.log(`\nNão consegui falar com o servidor em ${BASE}.`);
      console.log('Ele está rodando? Em outro terminal, na pasta backend: mvnw spring-boot:run');
    } else {
      console.log(`\nINTERROMPIDO: ${erro.message}`);
    }
  } finally {
    await limpar(a);
    await limpar(b);
  }
  console.log(`\n${oks} conferências ok, ${falhas} com problema`);
  console.log(falhas === 0 ? 'TUDO CERTO' : 'COM PROBLEMAS');
  process.exit(falhas === 0 ? 0 : 1);
}

principal();