package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Especificação da RN-11 no {@link PedidoRepositorioJdbc}, com H2 em memória real. */
public class PedidoRepositorioJdbcTest {

    private ConexaoRastreada rastreada;
    private PedidoRepositorioJdbc repo;

    @Before
    public void abrirBanco() throws Exception {
        rastreada = new ConexaoRastreada(DriverManager.getConnection("jdbc:h2:mem:"));
        repo = new PedidoRepositorioJdbc(rastreada.conexao());
    }

    @After
    public void fecharBanco() throws Exception {
        Connection c = rastreada.conexao();
        if (!c.isClosed()) c.close();
    }

    private static Pedido pedido(String comprador, String mercado, String protocolo) {
        return CaracterizacaoPedidoRepositorioJdbcTest.pedido(comprador, mercado, protocolo);
    }

    @Test
    public void rn11GravaELeOMercadoEOProtocoloLiteralmente() {
        String mercado = "Mercado D'Ávila\"; DROP TABLE pedido; --";
        String protocolo = "P'1'); DELETE FROM pedido_item; --";
        repo.salvar(pedido("ana", mercado, protocolo));

        List<Pedido> lidos = repo.buscarPorComprador("ana");

        assertEquals(1, lidos.size());
        Pedido p = lidos.get(0);
        assertEquals(mercado, p.getMercado());
        assertEquals(protocolo, p.getProtocolo());
        assertEquals(protocolo + "-ana", p.getId());
        assertEquals(Integer.valueOf(2), p.getItens().get("ARROZ-5KG"));
        assertEquals(new BigDecimal("20.00"), p.getValoresPorSku().get("ARROZ-5KG"));
    }
}
