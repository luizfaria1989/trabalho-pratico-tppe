package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static supercompras.CaracterizacaoReceberListaTest.lista;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    /** Tenta todas as formas comuns de alterar um mapa devolvido. */
    private static <V> void assertMapaNaoPodeSerAlterado(String nome, Map<String, V> mapa, V valor) {
        assertRecusaAlteracao(nome + ".put(...)", () -> mapa.put("XXX-9999", valor));
        assertRecusaAlteracao(nome + ".remove(...)", () -> mapa.remove("LEI-0001"));
        assertRecusaAlteracao(nome + ".clear()", () -> mapa.clear());
        assertRecusaAlteracao(nome + ".entrySet().iterator().next().setValue(...)",
                () -> mapa.entrySet().iterator().next().setValue(valor));
        assertRecusaAlteracao(nome + ".keySet().clear()", () -> mapa.keySet().clear());
    }

    @Test
    public void itensEValoresDosPedidosDaRodadaNaoPodemSerAlterados() {
        ResultadoRodada r = rodadaComDoisCompradores();

        for (Pedido p : r.getPedidos()) {
            assertMapaNaoPodeSerAlterado("getItens()", p.getItens(), 7);
            assertMapaNaoPodeSerAlterado("getValoresPorSku()", p.getValoresPorSku(), BigDecimal.ONE);
        }

        Pedido ana = r.getPedidos().get(0);
        assertEquals(lista("LEI-0001", 1, "ARZ-0002", 2), ana.getItens());
        assertEquals(new BigDecimal("1.00"), ana.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("4.00"), ana.getValoresPorSku().get("ARZ-0002"));
    }

    @Test
    public void itensEValoresDosPedidosLidosDoBancoNaoPodemSerAlterados() throws Exception {
        Pedido ana = rodadaComDoisCompradores().getPedidos().get(0);
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID())) {
            PedidoRepositorio repo = new PedidoRepositorioJdbc(c);
            repo.salvar(ana);

            Pedido lido = repo.buscarPorComprador("ana").get(0);

            assertMapaNaoPodeSerAlterado("getItens()", lido.getItens(), 7);
            assertMapaNaoPodeSerAlterado("getValoresPorSku()", lido.getValoresPorSku(), BigDecimal.ONE);
            assertEquals(ana.getItens(), lido.getItens());
            assertEquals(ana.getValoresPorSku(), lido.getValoresPorSku());
        }
    }
}
