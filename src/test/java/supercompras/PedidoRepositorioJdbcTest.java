package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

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

    @Test
    public void rn11BuscaComInjecaoNaoDevolvePedidosDeOutros() {
        repo.salvar(pedido("ana", "M", "P-1"));
        repo.salvar(pedido("bia", "M", "P-1"));

        assertTrue(repo.buscarPorComprador("x' OR '1'='1").isEmpty());
        assertTrue(repo.buscarPorComprador("ana' OR comprador_id <> 'ana").isEmpty());
    }

    @Test
    public void rn11BuscaComIdForaDoFormatoDevolveListaVazia() {
        // gravados direto no repositório, sem passar pela barricada do receberLista
        List<String> foraDoFormato = Arrays.asList(null, "", "ab", "Ana", " ana", "ana ", "ana\n",
                "joão", "_ana", "a".repeat(31), "ana;bia", "\u0661\u0662\u0663");
        for (String id : foraDoFormato) {
            if (id != null && !id.isEmpty()) repo.salvar(pedido(id, "M", "P-1"));
        }
        int consultasAntes = rastreada.statementsCriados();

        for (String id : foraDoFormato) {
            assertTrue("id: " + id, repo.buscarPorComprador(id).isEmpty());
        }
        assertEquals("não deve nem consultar o banco", consultasAntes, rastreada.statementsCriados());
    }

    @Test
    public void rn11BuscaNaoAlteraOBanco() {
        repo.salvar(pedido("ana", "M", "P-1"));

        repo.buscarPorComprador("x'; DELETE FROM pedido_item; DELETE FROM pedido; --");
        repo.buscarPorComprador("x'; DROP TABLE pedido; --");

        List<Pedido> lidos = repo.buscarPorComprador("ana");
        assertEquals(1, lidos.size());
        assertEquals(Integer.valueOf(2), lidos.get(0).getItens().get("ARROZ-5KG"));
    }

    @Test
    public void rn11BuscaDevolveSoOsPedidosDoComprador() {
        repo.salvar(pedido("ana.souza-1", "M", "P-1"));
        repo.salvar(pedido("bia_2", "M", "P-1"));
        repo.salvar(pedido("bia_2", "M", "P-2"));

        List<Pedido> lidos = repo.buscarPorComprador("bia_2");

        assertEquals(2, lidos.size());
        for (Pedido p : lidos) assertEquals("bia_2", p.getCompradorId());
        assertEquals(1, repo.buscarPorComprador("ana.souza-1").size());
    }

    @Test
    public void rn11GravaNomesLongosEValoresAltosSemCortar() {
        String mercado = "Mercado ".repeat(100);          // 800 caracteres
        String protocolo = "PROTOCOLO-".repeat(30);       // 300 caracteres, e o id fica maior ainda
        BigDecimal alto = new BigDecimal("123456789012345678901234567890.99");
        // frete zero: subtotal e total (calculados pelo Pedido) ficam iguais a alto
        Pedido p = new Pedido(protocolo, "ana", mercado, Map.of("ARROZ-5KG", 2),
                Map.of("ARROZ-5KG", alto), new BigDecimal("0.00"));
        repo.salvar(p);

        List<Pedido> lidos = repo.buscarPorComprador("ana");

        assertEquals(1, lidos.size());
        Pedido lido = lidos.get(0);
        assertEquals(mercado, lido.getMercado());
        assertEquals(protocolo, lido.getProtocolo());
        assertEquals(protocolo + "-ana", lido.getId());
        assertEquals(alto, lido.getValoresPorSku().get("ARROZ-5KG"));
        assertEquals(alto, lido.getSubtotal());
        assertEquals(alto, lido.getTotal());
    }
}
