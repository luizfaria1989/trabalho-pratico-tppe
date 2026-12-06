package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * RN-12: robustez do {@link PedidoRepositorioJdbc} contra um H2 em memória de verdade.
 *
 * <p>A {@link ConexaoRastreada} anota quais recursos JDBC ficaram abertos, se a conexão foi
 * fechada e permite simular falhas do banco.
 */
public class PedidoRepositorioJdbcRobustezTest {

    private ConexaoRastreada rastreada;

    @Before
    public void abrirBanco() throws SQLException {
        // "jdbc:h2:mem:" sem nome: banco privado desta conexão, some ao fechá-la.
        rastreada = new ConexaoRastreada(DriverManager.getConnection("jdbc:h2:mem:"));
    }

    @After
    public void fecharBanco() throws SQLException {
        // o teste é o dono da conexão: quem fecha é ele, nunca o repositório
        rastreada.fecharConexaoReal();
    }

    /** Pedido de exemplo com dois SKUs. */
    static Pedido pedido(String compradorId) {
        return pedido("P-1", compradorId);
    }

    static Pedido pedido(String protocolo, String compradorId) {
        return new Pedido(protocolo, compradorId, "Mercado Bom",
                Map.of("LEI-0001", 2, "ARZ-0002", 1),
                Map.of("LEI-0001", new BigDecimal("5.00"), "ARZ-0002", new BigDecimal("3.50")),
                new BigDecimal("1.50"));
    }

    @Test
    public void nuncaFechaAConexaoQueRecebeu() throws SQLException {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        repo.salvar(pedido("ana"));
        repo.buscarPorComprador("ana");
        try {
            repo.salvar(pedido("ana")); // id repetido: falha no banco
        } catch (PersistenciaException esperado) {
            // o caminho de falha também não pode fechar a conexão
        }

        assertFalse("o repositório não é dono da conexão", rastreada.fechouConexao());
        assertFalse(rastreada.real().isClosed());
    }

    @Test
    public void construtorCriaOEsquemaSeNaoExisteSemApagarOQueJaExiste() {
        new PedidoRepositorioJdbc(rastreada.conexao()).salvar(pedido("ana"));

        // um segundo repositório sobre o mesmo banco não pode recriar (nem limpar) as tabelas
        PedidoRepositorio outro = new PedidoRepositorioJdbc(rastreada.conexao());

        List<Pedido> lidos = outro.buscarPorComprador("ana");
        assertEquals(1, lidos.size());
        assertEquals("P-1-ana", lidos.get(0).getId());
        assertEquals(new BigDecimal("10.00"), lidos.get(0).getTotal());
    }

    /** Falha SQL tem de chegar como PersistenciaException, com a SQLException original como causa. */
    private static void assertFalhaSqlViraPersistencia(String operacao, Runnable acao) {
        try {
            acao.run();
            fail(operacao + ": a falha do banco foi engolida");
        } catch (PersistenciaException e) {
            assertTrue(operacao + ": a causa deve ser a SQLException, foi " + e.getCause(),
                    e.getCause() instanceof SQLException);
        }
    }

    @Test
    public void falhaSqlAoSalvarViraPersistenciaException() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        repo.salvar(pedido("ana"));

        assertFalhaSqlViraPersistencia("salvar com id repetido", () -> repo.salvar(pedido("ana")));
    }

    @Test
    public void falhaSqlAoBuscarViraPersistenciaException() throws SQLException {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.fecharConexaoReal(); // banco caiu

        assertFalhaSqlViraPersistencia("buscar", () -> repo.buscarPorComprador("ana"));
    }

    @Test
    public void falhaSqlAoCriarOEsquemaViraPersistenciaException() throws SQLException {
        rastreada.fecharConexaoReal(); // banco caiu antes de o repositório nascer

        assertFalhaSqlViraPersistencia("construtor", () -> new PedidoRepositorioJdbc(rastreada.conexao()));
    }

    @Test
    public void falhaAoGravarOsItensDesfazOPedidoInteiro() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.falhandoAoExecutar("pedido_item"); // o cabeçalho grava, os itens não

        assertFalhaSqlViraPersistencia("salvar", () -> repo.salvar(pedido("ana")));

        rastreada.semFalhasAoExecutar();
        assertEquals("pedido sem itens não pode ficar no banco", List.of(), repo.buscarPorComprador("ana"));
    }

    /** Salva um pedido com sucesso e outro com falha, partindo do autocommit dado. */
    private void assertDevolveOAutoCommitEncontrado(boolean autoCommitInicial) throws SQLException {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.real().setAutoCommit(autoCommitInicial);

        repo.salvar(pedido("ana"));
        assertEquals("depois de salvar com sucesso", autoCommitInicial, rastreada.real().getAutoCommit());

        try {
            repo.salvar(pedido("ana")); // id repetido
            fail("o segundo salvar deveria falhar");
        } catch (PersistenciaException esperado) {
            assertEquals("depois de falhar ao salvar", autoCommitInicial, rastreada.real().getAutoCommit());
        }
    }

    @Test
    public void devolveAConexaoComAutoCommitLigadoSeAssimAEncontrou() throws SQLException {
        assertDevolveOAutoCommitEncontrado(true);
    }

    @Test
    public void devolveAConexaoComAutoCommitDesligadoSeAssimAEncontrou() throws SQLException {
        assertDevolveOAutoCommitEncontrado(false);
    }

    /** Salva esperando falha e devolve a PersistenciaException. */
    private static PersistenciaException salvarEsperandoFalha(PedidoRepositorio repo, Pedido p) {
        try {
            repo.salvar(p);
            throw new AssertionError("salvar deveria lançar PersistenciaException");
        } catch (PersistenciaException e) {
            return e;
        }
    }

    /** Mensagens de todas as exceções suprimidas, na PersistenciaException ou na sua causa. */
    private static List<String> suprimidas(PersistenciaException e) {
        List<String> mensagens = new ArrayList<>();
        for (Throwable t : e.getSuppressed()) {
            mensagens.add(t.getMessage());
        }
        for (Throwable t : e.getCause().getSuppressed()) {
            mensagens.add(t.getMessage());
        }
        return mensagens;
    }

    @Test
    public void falhaNoRollbackNaoEscondeAFalhaOriginal() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.falhandoAoExecutar("pedido_item").falhandoNoRollback();

        PersistenciaException e = salvarEsperandoFalha(repo, pedido("ana"));

        assertEquals("a causa é a falha original", "falha simulada ao executar SQL", e.getCause().getMessage());
        assertTrue("a falha do rollback fica como suprimida: " + suprimidas(e),
                suprimidas(e).contains("falha simulada no rollback"));
    }

    @Test
    public void falhaAoReligarOAutoCommitNaoEscondeAFalhaOriginal() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.falhandoAoExecutar("pedido_item").falhandoAoReligarAutoCommit();

        PersistenciaException e = salvarEsperandoFalha(repo, pedido("ana"));

        assertEquals("a causa é a falha original", "falha simulada ao executar SQL", e.getCause().getMessage());
        assertTrue("a falha ao religar o autocommit fica como suprimida: " + suprimidas(e),
                suprimidas(e).contains("falha simulada ao religar o autocommit"));
    }

    @Test
    public void falhaAoReligarOAutoCommitDepoisDeGravarNaoEEngolida() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.falhandoAoReligarAutoCommit();

        PersistenciaException e = salvarEsperandoFalha(repo, pedido("ana"));

        assertEquals("falha simulada ao religar o autocommit", e.getCause().getMessage());
    }

    /** Nenhum recurso JDBC pode ficar aberto, e a operação precisa ter criado algum (senão nada provou). */
    private void assertTodosOsRecursosFechados(String caminho) {
        assertTrue(caminho + ": nenhum Statement foi criado", rastreada.statementsCriados() > 0);
        assertEquals(caminho + ": recursos JDBC abertos", 0, rastreada.recursosAbertos());
    }

    @Test
    public void construtorFechaOsRecursosQueAbre() {
        new PedidoRepositorioJdbc(rastreada.conexao());

        assertTodosOsRecursosFechados("construtor");
    }

    @Test
    public void salvarFechaOsRecursosQuandoGrava() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.esquecerRecursos();

        repo.salvar(pedido("ana"));

        assertTodosOsRecursosFechados("salvar com sucesso");
    }

    @Test
    public void salvarFechaOsRecursosQuandoFalha() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        rastreada.esquecerRecursos();
        rastreada.falhandoAoExecutar("pedido_item");

        salvarEsperandoFalha(repo, pedido("ana"));

        assertTodosOsRecursosFechados("salvar com falha");
    }

    @Test
    public void buscarFechaOsRecursosQuandoLe() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        repo.salvar(pedido("P-1", "ana"));
        repo.salvar(pedido("P-2", "ana"));
        rastreada.esquecerRecursos();

        assertEquals(2, repo.buscarPorComprador("ana").size());

        assertTodosOsRecursosFechados("buscar com sucesso");
    }

    @Test
    public void buscarFechaOsRecursosQuandoFalhaNoMeioDaLeitura() {
        PedidoRepositorio repo = new PedidoRepositorioJdbc(rastreada.conexao());
        repo.salvar(pedido("ana"));
        rastreada.esquecerRecursos();
        rastreada.falhandoAoExecutar("pedido_item"); // lê o pedido, falha ao ler os itens

        assertFalhaSqlViraPersistencia("buscar", () -> repo.buscarPorComprador("ana"));

        assertTodosOsRecursosFechados("buscar com falha");
    }
}
