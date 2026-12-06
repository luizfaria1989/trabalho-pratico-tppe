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

public class PedidoRepositorioJdbc implements PedidoRepositorio {
    private final Connection conexao;

    public PedidoRepositorioJdbc(Connection conexao) {
        this.conexao = conexao;
        try (Statement s = conexao.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS pedido (id VARCHAR PRIMARY KEY, comprador_id VARCHAR, "
                    + "mercado VARCHAR, protocolo VARCHAR, subtotal DECIMAL(1000,2), frete DECIMAL(1000,2), total DECIMAL(1000,2))");
            s.execute("CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR, sku VARCHAR, "
                    + "quantidade INT, valor DECIMAL(1000,2))");
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao criar o esquema de pedidos", e);
        }
    }

    public void salvar(Pedido p) {
        boolean autoCommitOriginal;
        try {
            autoCommitOriginal = conexao.getAutoCommit();
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao salvar o pedido", e);
        }
        SQLException falha = null;
        boolean confirmado = false;
        try {
            conexao.setAutoCommit(false);
            try (PreparedStatement s = conexao.prepareStatement("INSERT INTO pedido VALUES (?, ?, ?, ?, ?, ?, ?)");
                    PreparedStatement si = conexao.prepareStatement("INSERT INTO pedido_item VALUES (?, ?, ?, ?)")) {
                s.setString(1, p.getId());
                s.setString(2, p.getCompradorId());
                s.setString(3, p.getMercado());
                s.setString(4, p.getProtocolo());
                s.setBigDecimal(5, p.getSubtotal());
                s.setBigDecimal(6, p.getFrete());
                s.setBigDecimal(7, p.getTotal());
                s.executeUpdate();
                for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
                    si.setString(1, p.getId());
                    si.setString(2, e.getKey());
                    si.setInt(3, e.getValue());
                    si.setBigDecimal(4, p.getValoresPorSku().get(e.getKey()));
                    si.executeUpdate();
                }
            }
            conexao.commit();
            confirmado = true;
        } catch (SQLException e) {
            falha = e;
        } finally {
            if (!confirmado) {
                try {
                    conexao.rollback();
                } catch (SQLException e) {
                    falha = acumular(falha, e);
                }
            }
            try {
                conexao.setAutoCommit(autoCommitOriginal);
            } catch (SQLException e) {
                falha = acumular(falha, e);
            }
        }
        if (falha != null) {
            throw new PersistenciaException("falha ao salvar o pedido", falha);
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

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        if (!identificadorValido(compradorId)) {
            return r;
        }
        try (PreparedStatement s = conexao.prepareStatement("SELECT * FROM pedido WHERE comprador_id = ?")) {
            s.setString(1, compradorId);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    r.add(lerPedido(rs));
                }
            }
        } catch (SQLException e) {
            throw new PersistenciaException("falha ao buscar pedidos", e);
        }
        return r;
    }

    private Pedido lerPedido(ResultSet rs) throws SQLException {
        Map<String, Integer> itens = new HashMap<>();
        Map<String, BigDecimal> valores = new HashMap<>();
        lerItens(rs.getString("id"), itens, valores);
        return new Pedido(rs.getString("protocolo"), rs.getString("comprador_id"), rs.getString("mercado"),
                itens, valores, rs.getBigDecimal("frete"));
    }

    private void lerItens(String pedidoId, Map<String, Integer> itens, Map<String, BigDecimal> valores)
            throws SQLException {
        try (PreparedStatement s = conexao.prepareStatement("SELECT * FROM pedido_item WHERE pedido_id = ?")) {
            s.setString(1, pedidoId);
            try (ResultSet ri = s.executeQuery()) {
                while (ri.next()) {
                    itens.put(ri.getString("sku"), ri.getInt("quantidade"));
                    valores.put(ri.getString("sku"), ri.getBigDecimal("valor"));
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
