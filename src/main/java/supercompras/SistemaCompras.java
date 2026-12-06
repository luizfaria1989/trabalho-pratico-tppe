package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    private final List<Mercado> mercados;
    private final PedidoRepositorio repo;
    private final Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
    static int contador = 0;

    /** RN-02: limite máximo de itens permitidos em uma lista de compras. */
    private static final int MAX_ITENS_POR_LISTA = 20;

    /** RN-05: todo valor monetário vale com 2 casas decimais. */
    private static final int CASAS = 2;

    /** RN-04: preço unitário abaixo de um centavo não é cotação válida. */
    private static final BigDecimal PRECO_MINIMO = new BigDecimal("0.01");

    private static final Logger LOGGER = Logger.getLogger(SistemaCompras.class.getName());

    /** Padrão de caracteres de controle usados em tentativas de Log Injection. */
    private static final Pattern CONTROLE_LOG = Pattern.compile("[\\r\\n\\p{Cntrl}]");

    /** Log seguro: nunca deixa o valor de um mercado injetar linhas no log. */
    private static String sanitizarLog(String valor) {
        if (valor == null) {
            return "<nulo>";
        }
        return CONTROLE_LOG.matcher(valor).replaceAll(" ");
    }

    private static void registrarDesqualificacao(String nome, String motivo) {
        LOGGER.warning("Mercado desqualificado (" + sanitizarLog(nome) + "): " + motivo);
    }

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        if (mercados == null || mercados.isEmpty()) {
            throw new IllegalArgumentException("SistemaCompras exige ao menos um mercado; recebido: "
                    + (mercados == null ? "null" : "lista vazia"));
        }
        if (repo == null) {
            throw new IllegalArgumentException("SistemaCompras exige um repositório de pedidos nao nulo");
        }
        this.mercados = List.copyOf(mercados);
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        try {
            registrarListaValida(compradorId, itens);
        } catch (EntradaInvalidaException e) {
            LogSeguro.aviso(LOGGER, "Lista de compras recusada: " + e.getMessage());
            throw e;
        }
    }

    private void registrarListaValida(String compradorId, Map<String, Integer> itens) {
        Comprador comprador = new Comprador(compradorId);
        if (listas.containsKey(comprador.id())) {
            throw new EntradaInvalidaException("Comprador já enviou lista nesta rodada");
        }
        Map<String, Integer> copia = copiarItens(itens);
        ListaCompras.validar(copia);
        listas.put(comprador.id(), Collections.unmodifiableMap(copia));
    }

    private static Map<String, Integer> copiarItens(Map<String, Integer> itens) {
        if (itens == null) {
            throw new EntradaInvalidaException("Lista inválida");
        }
        Map<String, Integer> copia = new LinkedHashMap<>();
        int lidos = 0;
        try {
            for (Map.Entry<String, Integer> item : itens.entrySet()) {
                if (++lidos > MAX_ITENS_POR_LISTA) {
                    throw new EntradaInvalidaException("Lista inválida");
                }
                copia.put(item.getKey(), item.getValue());
            }
        } catch (RuntimeException e) {
            throw new EntradaInvalidaException("Lista inválida");
        }
        return copia;
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        if (listas.isEmpty()) {
            throw new IllegalStateException(
                    "fecharRodada exige ao menos uma lista recebida; nenhuma lista pendente nesta rodada");
        }
        contador++;
        // junta todas as listas
        Map<String, Integer> lote = agruparLote();
        // pede cotacao pra todo mundo
        List<Cotacao> cotacoes = cotarMercados(lote);
        if (cotacoes.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado devolveu cotação válida para o lote");
        }
        // compra, tentando da cotação mais barata para a mais cara
        Compra compra = comprarComFailOver(cotacoes, lote);
        // RN-10: com a compra confirmada a rodada se encerra, mesmo que a persistência falhe depois
        Map<String, Map<String, Integer>> listasDaRodada = new LinkedHashMap<>(listas);
        listas.clear();
        Map<String, BigDecimal> precosDoVencedor = compra.cotacao().precos();
        String protocolo = compra.protocolo();
        ResultadoRodada r = new ResultadoRodada();
        r.mercadoVencedor = compra.cotacao().nome();
        r.protocolo = protocolo;
        BigDecimal freteLote = compra.cotacao().frete();
        // divide entre os compradores
        BigDecimal totalLote = fracionarESalvar(r, lote, listasDaRodada, protocolo,
                precosDoVencedor, freteLote);
        r.totalLote = totalLote;
        return r;
    }

    private Map<String, Integer> agruparLote() {
        Map<String, Integer> lote = new TreeMap<>();
        for (Map<String, Integer> itensComprador : listas.values()) {
            for (Map.Entry<String, Integer> item : itensComprador.entrySet()) {
                lote.merge(item.getKey(), item.getValue(), Integer::sum);
            }
        }
        // RN-03: o lote entregue aos mercados é imutável
        return Collections.unmodifiableMap(lote);
    }

    /**
     * Uma cotação de um mercado. A RN-08 percorre todas, da menor para a maior.
     *
     * <p>{@code nome} é o nome lido uma única vez, na cotação: o mercado é externo e não
     * confiável, então nunca é consultado de novo (ele poderia responder outro nome).
     */
    private record Cotacao(Mercado mercado, String nome, Map<String, BigDecimal> precos,
            BigDecimal frete, BigDecimal total) {
    }

    /** RN-05: arredonda para 2 casas com HALF_EVEN, linha a linha. */
    private static BigDecimal arredondar(BigDecimal x) {
        return x.setScale(CASAS, RoundingMode.HALF_EVEN);
    }

    /** RN-05: soma dos itens do lote, arredondando linha a linha. */
    private static BigDecimal totalDosItens(Map<String, BigDecimal> precos, Map<String, Integer> lote) {
        BigDecimal total = BigDecimal.ZERO.setScale(CASAS);
        for (String sku : lote.keySet()) {
            BigDecimal preco = precos.get(sku);
            if (preco != null) {
                total = total.add(arredondar(preco.multiply(BigDecimal.valueOf(lote.get(sku)))));
            }
        }
        return total;
    }

    private List<Cotacao> cotarMercados(Map<String, Integer> lote) {
        List<Cotacao> cotacoes = new ArrayList<>();
        for (Mercado m : mercados) {
            cotarMercado(m, lote).ifPresent(cotacoes::add);
        }
        cotacoes.sort(Comparator.comparing(Cotacao::total)
                .thenComparing(Cotacao::nome));
        return cotacoes;
    }

    /** RN-04: executa a cotação defensiva de um único mercado. */
    private Optional<Cotacao> cotarMercado(Mercado m, Map<String, Integer> lote) {
        String nome = null;
        try {
            nome = m.nome();
            if (!nomeValido(nome)) {
                LOGGER.warning("Mercado desqualificado: nome invalido (" + sanitizarLog(nome) + ")");
                return Optional.empty();
            }
            Map<String, BigDecimal> precos = m.cotarPrecosUnitarios(lote);
            if (precos == null) {
                registrarDesqualificacao(nome, "mapa de precos nulo");
                return Optional.empty();
            }
            if (!temPrecoValidoParaTodoOLote(precos, lote, nome)) {
                return Optional.empty();
            }
            // RN-04: cópia defensiva — os preços valem no instante da cotação
            Map<String, BigDecimal> copia = Map.copyOf(precos);
            BigDecimal frete = m.frete(lote);
            if (!freteValido(frete)) {
                registrarDesqualificacao(nome, "frete invalido");
                return Optional.empty();
            }
            BigDecimal total = totalDosItens(copia, lote).add(arredondar(frete));
            return Optional.of(new Cotacao(m, nome, copia, frete, total));
        } catch (MercadoIndisponivelException | RuntimeException e) {
            registrarDesqualificacao(nome, sanitizarLog(e.getClass().getSimpleName()));
            return Optional.empty();
        }
    }

    private static boolean nomeValido(String nome) {
        return nome != null && !nome.isBlank();
    }

    private static boolean freteValido(BigDecimal frete) {
        return frete != null && frete.compareTo(BigDecimal.ZERO) >= 0;
    }

    /** RN-04: o mercado precisa ter preço válido para todos os SKUs do lote. */
    private static boolean temPrecoValidoParaTodoOLote(
            Map<String, BigDecimal> precos, Map<String, Integer> lote, String nome) {
        for (String sku : lote.keySet()) {
            BigDecimal p = precos.get(sku);
            if (p == null || p.compareTo(PRECO_MINIMO) < 0) {
                registrarDesqualificacao(nome, "preco invalido para SKU " + sanitizarLog(sku));
                return false;
            }
        }
        return true;
    }

    /** A cotação que aceitou a compra e o protocolo que ela devolveu. */
    private record Compra(Cotacao cotacao, String protocolo) {
    }

    /** Invariante da RN-08: a fila de cotações está ordenada da mais barata para a mais cara. */
    static boolean emOrdemCrescenteDeTotal(List<BigDecimal> totais) {
        for (int i = 1; i < totais.size(); i++) {
            if (totais.get(i - 1).compareTo(totais.get(i)) > 0) {
                return false;
            }
        }
        return true;
    }

    private Compra comprarComFailOver(List<Cotacao> cotacoes, Map<String, Integer> lote) {
        assert emOrdemCrescenteDeTotal(cotacoes.stream().map(Cotacao::total).toList())
                : "RN-08 exige as cotações ordenadas da mais barata para a mais cara";
        for (Cotacao c : cotacoes) {
            try {
                String protocolo = c.mercado().comprar(lote, c.precos());
                if (protocolo == null || protocolo.isBlank()) {
                    continue; // sem protocolo não há comprovante: a compra não vale
                }
                return new Compra(c, protocolo);
            } catch (MercadoIndisponivelException | RuntimeException e) {
                // mercado recusou a compra: tenta o próximo da fila
            }
        }
        throw new CompraNaoRealizadaException("nenhum mercado aceitou a compra do lote");
    }

    private BigDecimal fracionarESalvar(ResultadoRodada r,
            Map<String, Integer> lote, Map<String, Map<String, Integer>> listasDaRodada, String protocolo,
            Map<String, BigDecimal> precosDoVencedor, BigDecimal freteLote) {
        Fracionador.Fracionamento f = Fracionador.calcular(lote, precosDoVencedor, listasDaRodada, freteLote);
        for (String c : new TreeMap<>(listasDaRodada).keySet()) {
            Pedido p = new Pedido();
            p.setId(protocolo + "-" + c);
            p.setCompradorId(c);
            p.setMercado(r.mercadoVencedor);
            p.setProtocolo(protocolo);
            p.setItens(listasDaRodada.get(c));
            p.setValoresPorSku(f.valoresPorComprador().get(c));
            p.setSubtotal(f.subtotais().get(c));
            p.setFrete(f.fretes().get(c));
            p.setTotal(f.subtotais().get(c).add(f.fretes().get(c)));
            r.pedidos.add(p);
        }
        salvarTodos(r.pedidos, protocolo, r.mercadoVencedor);
        return f.totalLote();
    }

    /**
     * RN-10: entrega os pedidos ao repositório um a um, na ordem recebida. A falha de um
     * pedido não impede o salvamento dos demais; ao final, se algum falhou, lança
     * {@link PersistenciaException} com protocolo e mercado da compra já confirmada, a
     * primeira falha como causa e as demais como suprimidas. {@link Error} propaga.
     */
    private void salvarTodos(List<Pedido> pedidos, String protocolo, String mercado) {
        List<RuntimeException> falhas = new ArrayList<>();
        for (Pedido p : pedidos) {
            try {
                repo.salvar(p);
            } catch (RuntimeException e) {
                falhas.add(e);
            }
        }
        if (falhas.isEmpty()) {
            return;
        }
        PersistenciaException erro = new PersistenciaException(
                "compra confirmada, mas houve falha ao salvar pedidos; protocolo "
                + protocolo + ", mercado " + mercado, falhas.get(0));
        for (RuntimeException outra : falhas.subList(1, falhas.size())) {
            erro.addSuppressed(outra);
        }
        // RN-11: protocolo e nome vêm do mercado; no log, nunca permitir quebra de linha
        LOGGER.warning("Falha ao salvar " + falhas.size() + " pedido(s) de compra confirmada; protocolo "
                + sanitizarLog(protocolo) + ", mercado " + sanitizarLog(mercado));
        throw erro;
    }
}