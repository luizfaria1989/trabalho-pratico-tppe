package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Testes de caracterização do {@link PedidoRepositorioJdbc}: registram o que o
 * legado faz HOJE com um H2 em memória real, inclusive os defeitos. Os testes
 * "legado..." que afirmam um defeito são removidos ou atualizados no commit que
 * corrige a regra correspondente.
 */
public class CaracterizacaoPedidoRepositorioJdbcTest {

    private ConexaoRastreada rastreada;
    private PedidoRepositorioJdbc repo;
    private PrintStream errOriginal;

    @Before
    public void abrirBanco() throws Exception {
        // "jdbc:h2:mem:" sem nome: banco privado desta conexão, some ao fechá-la.
        rastreada = new ConexaoRastreada(DriverManager.getConnection("jdbc:h2:mem:"));
        repo = new PedidoRepositorioJdbc(rastreada.conexao());
        // o legado faz e.printStackTrace(): silencia para não sujar a saída dos testes
        errOriginal = System.err;
        System.setErr(new PrintStream(new ByteArrayOutputStream()));
    }

    @After
    public void fecharBanco() throws Exception {
        System.setErr(errOriginal);
        Connection c = rastreada.conexao();
        if (!c.isClosed()) c.close();
    }

    static Pedido pedido(String comprador, String mercado, String protocolo) {
        Pedido p = new Pedido();
        p.setId(protocolo + "-" + comprador);
        p.setCompradorId(comprador);
        p.setMercado(mercado);
        p.setProtocolo(protocolo);
        p.getItens().put("ARROZ-5KG", 2);
        p.getValoresPorSku().put("ARROZ-5KG", new BigDecimal("20.00"));
        p.setSubtotal(new BigDecimal("20.00"));
        p.setFrete(new BigDecimal("5.00"));
        p.setTotal(new BigDecimal("25.00"));
        return p;
    }

    @Test
    public void legadoGravaELeUmPedidoComTodosOsCampos() {
        repo.salvar(pedido("ana", "Mercado Bom", "P-1"));

        List<Pedido> lidos = repo.buscarPorComprador("ana");

        assertEquals(1, lidos.size());
        Pedido p = lidos.get(0);
        assertEquals("P-1-ana", p.getId());
        assertEquals("ana", p.getCompradorId());
        assertEquals("Mercado Bom", p.getMercado());
        assertEquals("P-1", p.getProtocolo());
        assertEquals(Integer.valueOf(2), p.getItens().get("ARROZ-5KG"));
        assertEquals(new BigDecimal("20.00"), p.getValoresPorSku().get("ARROZ-5KG"));
        assertEquals(new BigDecimal("20.00"), p.getSubtotal());
        assertEquals(new BigDecimal("5.00"), p.getFrete());
        assertEquals(new BigDecimal("25.00"), p.getTotal());
    }

    @Test
    public void legadoBuscaDevolveSoOsPedidosDoComprador() {
        repo.salvar(pedido("ana", "M", "P-1"));
        repo.salvar(pedido("bia", "M", "P-1"));

        List<Pedido> lidos = repo.buscarPorComprador("bia");

        assertEquals(1, lidos.size());
        assertEquals("bia", lidos.get(0).getCompradorId());
    }

    @Test
    public void legadoMercadoComAspaNaoESalvo() {
        // o SQL é montado por concatenação: a aspa fecha o literal e quebra o INSERT
        repo.salvar(pedido("ana", "Mercado D'Ávila", "P-1"));

        assertTrue(repo.buscarPorComprador("ana").isEmpty());
    }

    @Test
    public void legadoBuscaComInjecaoDevolvePedidosDeOutros() {
        repo.salvar(pedido("ana", "M", "P-1"));
        repo.salvar(pedido("bia", "M", "P-1"));

        List<Pedido> lidos = repo.buscarPorComprador("x' OR '1'='1");

        assertEquals(2, lidos.size());
    }

    @Test
    public void legadoEngoleAsFalhasComAConexaoFechada() throws Exception {
        rastreada.fecharConexaoReal();

        repo.salvar(pedido("ana", "M", "P-1"));
        List<Pedido> lidos = repo.buscarPorComprador("ana");

        assertTrue(lidos.isEmpty());
    }

    @Test
    public void legadoNaoFechaStatementsNemResultSets() {
        repo.salvar(pedido("ana", "M", "P-1"));
        repo.buscarPorComprador("ana");

        assertTrue(rastreada.recursosAbertos() > 0);
    }
}
