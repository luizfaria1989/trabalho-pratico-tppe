package supercompras;

import java.util.ArrayList;
import java.util.List;

/**
 * Dublê de {@link PedidoRepositorio} que guarda os pedidos numa lista, sem banco.
 *
 * <p>Pode simular falha no N-ésimo {@code salvar} (contando a partir de 1) e anota
 * cada chamada em {@link #eventos} como {@code "salvar:compradorId"}. A lista de
 * eventos pode ser a mesma de um {@link MercadoFalso}, para verificar a ordem das
 * chamadas entre mercado e repositório.
 */
class RepositorioEmMemoria implements PedidoRepositorio {

    final List<Pedido> salvos = new ArrayList<>();
    final List<String> eventos;
    private int chamadasSalvar;
    private int falharNaChamada = -1;
    private RuntimeException falha;

    RepositorioEmMemoria() {
        this(new ArrayList<>());
    }

    RepositorioEmMemoria(List<String> eventosCompartilhados) {
        this.eventos = eventosCompartilhados;
    }

    /** A {@code n}-ésima chamada a {@code salvar} (1, 2, ...) lança {@code falha}. */
    RepositorioEmMemoria falhandoNoSalvar(int n, RuntimeException falha) {
        this.falharNaChamada = n;
        this.falha = falha;
        return this;
    }

    @Override
    public void salvar(Pedido pedido) {
        chamadasSalvar++;
        eventos.add("salvar:" + pedido.getCompradorId());
        if (chamadasSalvar == falharNaChamada) {
            throw falha;
        }
        salvos.add(pedido);
    }

    @Override
    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> encontrados = new ArrayList<>();
        for (Pedido p : salvos) {
            if (p.getCompradorId().equals(compradorId)) {
                encontrados.add(p);
            }
        }
        return encontrados;
    }
}
