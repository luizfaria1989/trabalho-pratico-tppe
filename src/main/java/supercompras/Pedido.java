package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * O pedido de um comprador numa rodada. Imutável (RN-12).
 *
 * <p>Os valores derivados não são recebidos de fora, são calculados no construtor, para que
 * nunca fiquem inconsistentes (RN-09): {@code id = protocolo + "-" + compradorId},
 * {@code subtotal = soma dos valores por SKU} e {@code total = subtotal + frete}.
 *
 * <p>Os mapas recebidos são copiados (cópia defensiva) e guardados como não modificáveis:
 * nem quem construiu o pedido nem quem o recebe consegue alterá-lo depois.
 */
public final class Pedido {
    private final String id;
    private final String compradorId;
    private final String mercado;
    private final String protocolo;
    private final Map<String, Integer> itens;
    private final Map<String, BigDecimal> valoresPorSku;
    private final BigDecimal subtotal;
    private final BigDecimal frete;
    private final BigDecimal total;

    Pedido(String protocolo, String compradorId, String mercado, Map<String, Integer> itens,
            Map<String, BigDecimal> valoresPorSku, BigDecimal frete) {
        this.id = protocolo + "-" + compradorId;
        this.compradorId = compradorId;
        this.mercado = mercado;
        this.protocolo = protocolo;
        this.itens = Collections.unmodifiableMap(new TreeMap<>(itens));
        this.valoresPorSku = Collections.unmodifiableMap(new TreeMap<>(valoresPorSku));
        this.subtotal = somar(this.valoresPorSku);
        this.frete = frete;
        this.total = subtotal.add(frete);
    }

    private static BigDecimal somar(Map<String, BigDecimal> valores) {
        BigDecimal soma = Dinheiro.deCentavos(0);
        for (BigDecimal valor : valores.values()) {
            soma = soma.add(valor);
        }
        return soma;
    }

    public String getId() { return id; }
    public String getCompradorId() { return compradorId; }
    public String getMercado() { return mercado; }
    public String getProtocolo() { return protocolo; }
    /** RN-12: quem recebe o mapa não pode alterá-lo. */
    public Map<String, Integer> getItens() { return itens; }
    /** RN-12: quem recebe o mapa não pode alterá-lo. */
    public Map<String, BigDecimal> getValoresPorSku() { return valoresPorSku; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getFrete() { return frete; }
    public BigDecimal getTotal() { return total; }
}
