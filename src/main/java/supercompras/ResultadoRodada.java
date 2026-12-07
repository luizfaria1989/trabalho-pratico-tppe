package supercompras;

import java.math.BigDecimal;
import java.util.List;

/**
 * O resultado de uma rodada fechada com sucesso. Imutável (RN-12): nasce pronto e
 * {@link #getPedidos()} devolve uma lista que não pode ser alterada.
 */
public final class ResultadoRodada {
    private final String mercadoVencedor;
    private final String protocolo;
    private final BigDecimal totalLote;
    private final List<Pedido> pedidos;

    ResultadoRodada(String mercadoVencedor, String protocolo, BigDecimal totalLote, List<Pedido> pedidos) {
        this.mercadoVencedor = mercadoVencedor;
        this.protocolo = protocolo;
        this.totalLote = totalLote;
        this.pedidos = List.copyOf(pedidos);
    }

    public String getMercadoVencedor() { return mercadoVencedor; }
    public String getProtocolo() { return protocolo; }
    public BigDecimal getTotalLote() { return totalLote; }
    /** RN-12: quem recebe a lista não pode alterá-la. */
    public List<Pedido> getPedidos() { return pedidos; }
}
