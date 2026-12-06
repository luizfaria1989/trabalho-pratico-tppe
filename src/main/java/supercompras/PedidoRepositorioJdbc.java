package supercompras;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repositório de pedidos sobre JDBC.
 *
 * <ul>
 *   <li>RN-11: todo acesso usa {@link PreparedStatement} com parâmetros; nada é concatenado ao SQL.</li>
 *   <li>RN-12: não é dono da conexão, nunca a fecha. {@link #salvar} grava pedido e itens numa
 *       transação e devolve a conexão ao modo de autocommit em que a encontrou, inclusive quando
 *       falha. Toda falha SQL vira {@link PersistenciaException} com a {@link SQLException} como
 *       causa; nada é engolido. Todo {@link Statement} e {@link ResultSet} é aberto em
 *       try-with-resources.</li>
 * </ul>
 */
public class PedidoRepositorioJdbc implements PedidoRepositorio {

    private static final String CRIAR_TABELA_PEDIDO = "CREATE TABLE IF NOT EXISTS pedido ("
            + "id VARCHAR PRIMARY KEY, comprador_id VARCHAR, mercado VARCHAR, protocolo VARCHAR, "
            + "subtotal DECIMAL(1000,2), frete DECIMAL(1000,2), total DECIMAL(1000,2))";
    private static final String CRIAR_TABELA_PEDIDO_ITEM = "CREATE TABLE IF NOT EXISTS pedido_item ("
            + "pedido_id VARCHAR, sku VARCHAR, quantidade INT, valor DECIMAL(1000,2))";
    private static final String INSERIR_PEDIDO = "INSERT INTO pedido VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String INSERIR_ITEM = "INSERT INTO pedido_item VALUES (?, ?, ?, ?)";
    private static final String BUSCAR_PEDIDOS = "SELECT * FROM pedido WHERE comprador_id = ?";
    private static final String BUSCAR_ITENS = "SELECT * FROM pedido_item WHERE pedido_id = ?";

    private final Connection conexao;

    /** Cria o esquema se ele ainda não existir. */
    public PedidoRepositorioJdbc(Connection conexao) {
        this.conexao = conexao;
        try (Statement comando = conexao.createStatement()) {
            comando.execute(CRIAR_TABELA_PEDIDO);
            comando.execute(CRIAR_TABELA_PEDIDO_ITEM);
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao criar o esquema de pedidos", e);
        }
    }

    @Override
    public void salvar(Pedido pedido) {
        boolean autoCommitOriginal = autoCommitAtual();
        SQLException falha = null;
        boolean confirmado = false;
        try {
            conexao.setAutoCommit(false);
            gravar(pedido);
            conexao.commit();
            confirmado = true;
        } catch (SQLException e) {
            falha = e;
        } finally {
            if (!confirmado) {
                falha = desfazer(falha);
            }
            falha = restaurarAutoCommit(autoCommitOriginal, falha);
        }
        if (falha != null) {
            throw new PersistenciaException("falha ao salvar o pedido", falha);
        }
    }

    private boolean autoCommitAtual() {
        try {
            return conexao.getAutoCommit();
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao salvar o pedido", e);
        }
    }

    private void gravar(Pedido pedido) throws SQLException {
        try (PreparedStatement inserirPedido = conexao.prepareStatement(INSERIR_PEDIDO);
                PreparedStatement inserirItem = conexao.prepareStatement(INSERIR_ITEM)) {
            inserirPedido.setString(1, pedido.getId());
            inserirPedido.setString(2, pedido.getCompradorId());
            inserirPedido.setString(3, pedido.getMercado());
            inserirPedido.setString(4, pedido.getProtocolo());
            inserirPedido.setBigDecimal(5, pedido.getSubtotal());
            inserirPedido.setBigDecimal(6, pedido.getFrete());
            inserirPedido.setBigDecimal(7, pedido.getTotal());
            inserirPedido.executeUpdate();
            for (Map.Entry<String, Integer> item : pedido.getItens().entrySet()) {
                inserirItem.setString(1, pedido.getId());
                inserirItem.setString(2, item.getKey());
                inserirItem.setInt(3, item.getValue());
                inserirItem.setBigDecimal(4, pedido.getValoresPorSku().get(item.getKey()));
                inserirItem.executeUpdate();
            }
        }
    }

    /** Desfaz a transação; se o rollback falhar, essa falha não esconde a anterior. */
    private SQLException desfazer(SQLException falhaAnterior) {
        try {
            conexao.rollback();
            return falhaAnterior;
        } catch (SQLException e) {
            return acumular(falhaAnterior, e);
        }
    }

    /** Devolve a conexão ao modo em que foi encontrada; uma falha aqui não esconde a anterior. */
    private SQLException restaurarAutoCommit(boolean autoCommitOriginal, SQLException falhaAnterior) {
        try {
            conexao.setAutoCommit(autoCommitOriginal);
            return falhaAnterior;
        } catch (SQLException e) {
            return acumular(falhaAnterior, e);
        }
    }

    /** Nada é engolido: a primeira falha continua sendo a principal e as seguintes ficam suprimidas nela. */
    private static SQLException acumular(SQLException anterior, SQLException nova) {
        if (anterior == null) {
            return nova;
        }
        anterior.addSuppressed(nova);
        return anterior;
    }

    @Override
    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> pedidos = new ArrayList<>();
        if (!identificadorValido(compradorId)) {
            return pedidos;
        }
        try (PreparedStatement consulta = conexao.prepareStatement(BUSCAR_PEDIDOS)) {
            consulta.setString(1, compradorId);
            try (ResultSet linhas = consulta.executeQuery()) {
                while (linhas.next()) {
                    pedidos.add(lerPedido(linhas));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao buscar pedidos", e);
        }
        return pedidos;
    }

    private Pedido lerPedido(ResultSet linha) throws SQLException {
        Map<String, Integer> itens = new HashMap<>();
        Map<String, BigDecimal> valores = new HashMap<>();
        lerItens(linha.getString("id"), itens, valores);
        return new Pedido(linha.getString("protocolo"), linha.getString("comprador_id"),
                linha.getString("mercado"), itens, valores, linha.getBigDecimal("frete"));
    }

    private void lerItens(String pedidoId, Map<String, Integer> itens, Map<String, BigDecimal> valores)
            throws SQLException {
        try (PreparedStatement consulta = conexao.prepareStatement(BUSCAR_ITENS)) {
            consulta.setString(1, pedidoId);
            try (ResultSet linhas = consulta.executeQuery()) {
                while (linhas.next()) {
                    itens.put(linhas.getString("sku"), linhas.getInt("quantidade"));
                    valores.put(linhas.getString("sku"), linhas.getBigDecimal("valor"));
                }
            }
        }
    }

    /** Barricada da RN-11: só o formato da RN-01 chega ao banco. */
    private static boolean identificadorValido(String compradorId) {
        try {
            new Comprador(compradorId);
            return true;
        } catch (EntradaInvalidaException e) {
            return false;
        }
    }
}
