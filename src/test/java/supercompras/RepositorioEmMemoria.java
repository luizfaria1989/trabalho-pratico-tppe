package supercompras;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dublê de {@link PedidoRepositorio} que guarda os pedidos numa lista, sem banco.
 *
 * <p>Pode simular falha em uma ou mais chamadas {@code salvar} (contando a partir de 1) e anota
 * cada chamada em {@link #eventos} como {@code "salvar:compradorId"}. A lista de
 * eventos pode ser a mesma de um {@link MercadoFalso}, para verificar a ordem das
 * chamadas entre mercado e repositório.
 */
class RepositorioEmMemoria implements PedidoRepositorio {

    final List<Pedido> salvos = new ArrayList<>();
    final List<String> eventos;
    private int chamadasSalvar;
    /** Só guarda RuntimeException ou Error: os únicos que {@code salvar} pode lançar sem declarar. */
    private final Map<Integer, Throwable> falhasPorChamada = new HashMap<>();

    RepositorioEmMemoria() {
        this(new ArrayList<>());
    }

    RepositorioEmMemoria(List<String> eventosCompartilhados) {
        this.eventos = eventosCompartilhados;
    }

    /** A {@code n}-ésima chamada a {@code salvar} (1, 2, ...) lança {@code falha}. */
    RepositorioEmMemoria falhandoNoSalvar(int n, RuntimeException falha) {
        this.falhasPorChamada.put(n, falha);
        return this;
    }

    /** A {@code n}-ésima chamada a {@code salvar} lança um {@link Error} (problema da JVM, não do banco). */
    RepositorioEmMemoria falhandoNoSalvar(int n, Error erro) {
        this.falhasPorChamada.put(n, erro);
        return this;
    }

    @Override
    public void salvar(Pedido pedido) {
        chamadasSalvar++;
        eventos.add("salvar:" + pedido.getCompradorId());
        Throwable falha = falhasPorChamada.get(chamadasSalvar);
        if (falha instanceof RuntimeException e) {
            throw e;
        }
        if (falha instanceof Error e) {
            throw e;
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
