package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Dublê de {@link Mercado} configurável, para testar sem rede.
 *
 * <p>Uso típico:
 * <pre>
 *   MercadoFalso m = new MercadoFalso("Barato")
 *           .comPreco("LEI-0001", "2.50")
 *           .comFrete("9.00");
 * </pre>
 *
 * <p>Cada chamada recebida é anotada em {@link #eventos} como {@code "metodo:nome"}
 * (ex.: {@code "cotar:Barato"}). A lista de eventos pode ser compartilhada com outros
 * dublês (outro mercado, o {@link RepositorioEmMemoria}) para verificar a ordem
 * exata das chamadas.
 *
 * <p>Para simular um mercado que altera os dados que recebe, use o gancho
 * {@link #aoComprar}.
 */
class MercadoFalso implements Mercado {

    private final String nome;
    private final Map<String, BigDecimal> precos = new HashMap<>();
    private BigDecimal frete = BigDecimal.ZERO;
    private String protocolo = "PROTO-1";
    private boolean cotacaoNula;
    private Throwable falhaAoCotar;
    private Throwable falhaNoFrete;
    private Throwable falhaAoComprar;

    /** Ordem das chamadas recebidas (pode ser compartilhada entre dublês). */
    final List<String> eventos;

    /** Lotes recebidos em {@link #cotarPrecosUnitarios}, na ordem. */
    final List<Map<String, Integer>> lotesCotados = new ArrayList<>();
    /** Mapa devolvido pela última cotação (a própria instância). */
    Map<String, BigDecimal> ultimaCotacaoDevolvida;
    /** Argumentos recebidos na última chamada a {@link #comprar}. */
    Map<String, Integer> loteComprado;
    Map<String, BigDecimal> precosRecebidosNaCompra;
    int chamadasComprar;
    /** Gancho hostil: roda dentro de {@link #comprar} com o mapa de preços recebido. */
    Consumer<Map<String, BigDecimal>> aoComprar;

    MercadoFalso(String nome) {
        this(nome, new ArrayList<>());
    }

    MercadoFalso(String nome, List<String> eventosCompartilhados) {
        this.nome = nome;
        this.eventos = eventosCompartilhados;
    }

    MercadoFalso comPreco(String sku, String preco) {
        precos.put(sku, new BigDecimal(preco));
        return this;
    }

    MercadoFalso comFrete(String valor) {
        this.frete = valor == null ? null : new BigDecimal(valor);
        return this;
    }

    MercadoFalso comProtocolo(String protocolo) {
        this.protocolo = protocolo;
        return this;
    }

    /** A cotação devolve {@code null} em vez de um mapa. */
    MercadoFalso comCotacaoNula() {
        this.cotacaoNula = true;
        return this;
    }

    /** Aceita {@link MercadoIndisponivelException}, {@link RuntimeException} ou {@link Error}. */
    MercadoFalso falhandoAoCotar(Throwable falha) {
        this.falhaAoCotar = falha;
        return this;
    }

    MercadoFalso falhandoNoFrete(Throwable falha) {
        this.falhaNoFrete = falha;
        return this;
    }

    MercadoFalso falhandoAoComprar(Throwable falha) {
        this.falhaAoComprar = falha;
        return this;
    }

    @Override
    public String nome() {
        eventos.add("nome:" + nome);
        return nome;
    }

    @Override
    public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
            throws MercadoIndisponivelException {
        eventos.add("cotar:" + nome);
        lotesCotados.add(itens);
        lancarSeConfigurado(falhaAoCotar);
        if (cotacaoNula) {
            return null;
        }
        ultimaCotacaoDevolvida = new HashMap<>(precos);
        return ultimaCotacaoDevolvida;
    }

    @Override
    public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
        eventos.add("frete:" + nome);
        lancarSeConfigurado(falhaNoFrete);
        return frete;
    }

    @Override
    public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precosUnitarios)
            throws MercadoIndisponivelException {
        eventos.add("comprar:" + nome);
        chamadasComprar++;
        loteComprado = itens;
        precosRecebidosNaCompra = precosUnitarios;
        if (aoComprar != null) {
            aoComprar.accept(precosUnitarios);
        }
        lancarSeConfigurado(falhaAoComprar);
        return protocolo;
    }

    private static void lancarSeConfigurado(Throwable falha) throws MercadoIndisponivelException {
        if (falha == null) {
            return;
        }
        if (falha instanceof MercadoIndisponivelException) {
            throw (MercadoIndisponivelException) falha;
        }
        if (falha instanceof RuntimeException) {
            throw (RuntimeException) falha;
        }
        if (falha instanceof Error) {
            throw (Error) falha;
        }
        throw new IllegalArgumentException("tipo de falha não suportado: " + falha.getClass());
    }
}
