package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static supercompras.CaracterizacaoReceberListaTest.lista;

import java.util.List;

import org.junit.Test;

/**
 * RN-12: os objetos devolvidos ({@code getPedidos()}, {@code getItens()},
 * {@code getValoresPorSku()}) não podem ser alterados por quem os recebe.
 *
 * <p>Cada teste age como um chamador descuidado (ou mal-intencionado) que tenta mexer no
 * resultado: toda tentativa deve lançar {@link UnsupportedOperationException} e o
 * conteúdo deve continuar o mesmo.
 */
public class ObjetosDevolvidosImutaveisTest {

    /** Rodada com um mercado e dois compradores: ana (2 SKUs) e bia (1 SKU). */
    private ResultadoRodada rodadaComDoisCompradores() {
        MercadoFalso m = new MercadoFalso("M")
                .comPreco("LEI-0001", "1.00")
                .comPreco("ARZ-0002", "2.00");
        SistemaCompras s = new SistemaCompras(List.of(m), new RepositorioEmMemoria());
        s.receberLista("ana", lista("LEI-0001", 1, "ARZ-0002", 2));
        s.receberLista("bia", lista("LEI-0001", 3));
        return s.fecharRodada();
    }

    /** Falha se {@code alteracao} não for recusada com {@link UnsupportedOperationException}. */
    static void assertRecusaAlteracao(String descricao, Runnable alteracao) {
        try {
            alteracao.run();
            fail(descricao + " deveria lançar UnsupportedOperationException");
        } catch (UnsupportedOperationException esperado) {
            // a defesa funcionou
        }
    }

    @Test
    public void getPedidosNaoPodeSerAlterada() {
        ResultadoRodada r = rodadaComDoisCompradores();
        List<Pedido> pedidos = r.getPedidos();
        Pedido ana = pedidos.get(0);

        assertRecusaAlteracao("getPedidos().clear()", () -> pedidos.clear());
        assertRecusaAlteracao("getPedidos().remove(0)", () -> pedidos.remove(0));
        assertRecusaAlteracao("getPedidos().add(...)", () -> pedidos.add(ana));
        assertRecusaAlteracao("getPedidos().set(...)", () -> pedidos.set(1, ana));

        assertEquals(2, r.getPedidos().size());
        assertEquals("ana", r.getPedidos().get(0).getCompradorId());
        assertEquals("bia", r.getPedidos().get(1).getCompradorId());
    }
}
