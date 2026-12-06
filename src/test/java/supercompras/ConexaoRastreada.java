package supercompras;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Dublê de teste: embrulha uma {@link Connection} real (H2) com um Proxy do JDK e
 * anota cada Statement, PreparedStatement e ResultSet aberto através dela.
 * Serve para observar o repositório JDBC sem alterá-lo: quantas consultas fez e
 * quantos recursos deixou abertos.
 *
 * <p>Para a RN-12 ele também anota se alguém chamou {@code close()} na conexão e simula
 * falhas do banco: ao executar um SQL que contém um trecho, no {@code rollback()} e ao
 * religar o autocommit.
 */
final class ConexaoRastreada {

    private final Connection real;
    private final Connection proxy;
    private final List<Statement> statements = new ArrayList<>();
    private final List<ResultSet> resultSets = new ArrayList<>();
    /** SQL de cada PreparedStatement, para saber o que ele executa. */
    private final Map<Object, String> sqlPreparado = new IdentityHashMap<>();
    private boolean fechouConexao;
    private String falharAoExecutarSqlCom;
    private boolean falharNoRollback;
    private boolean falharAoReligarAutoCommit;

    ConexaoRastreada(Connection real) {
        this.real = real;
        this.proxy = embrulhar(Connection.class, real);
    }

    /** A conexão a entregar para o código sob teste. */
    Connection conexao() {
        return proxy;
    }

    /** Quantos Statements/PreparedStatements foram criados desde o início. */
    int statementsCriados() {
        return statements.size();
    }

    /** Quantos Statements e ResultSets ainda estão abertos. */
    int recursosAbertos() {
        int abertos = 0;
        try {
            for (Statement s : statements) {
                if (!s.isClosed()) abertos++;
            }
            for (ResultSet r : resultSets) {
                if (!r.isClosed()) abertos++;
            }
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException(e);
        }
        return abertos;
    }

    /** Se alguém chamou {@code close()} na conexão entregue ao código sob teste. */
    boolean fechouConexao() {
        return fechouConexao;
    }

    /** Esquece os recursos anotados até aqui (para observar só a próxima operação). */
    void esquecerRecursos() {
        statements.clear();
        resultSets.clear();
    }

    /** A conexão H2 real, para o teste conferir o estado dela. */
    Connection real() {
        return real;
    }

    /** Toda execução de SQL que contenha {@code trecho} (sem diferenciar maiúsculas) lança SQLException. */
    ConexaoRastreada falhandoAoExecutar(String trecho) {
        this.falharAoExecutarSqlCom = trecho.toUpperCase(Locale.ROOT);
        return this;
    }

    /** Volta a executar todo SQL normalmente. */
    ConexaoRastreada semFalhasAoExecutar() {
        this.falharAoExecutarSqlCom = null;
        return this;
    }

    /** {@code rollback()} lança SQLException (sem desfazer nada). */
    ConexaoRastreada falhandoNoRollback() {
        this.falharNoRollback = true;
        return this;
    }

    /** {@code setAutoCommit(true)} lança SQLException. */
    ConexaoRastreada falhandoAoReligarAutoCommit() {
        this.falharAoReligarAutoCommit = true;
        return this;
    }

    /** Fecha a conexão real (para simular falha de banco). */
    void fecharConexaoReal() throws java.sql.SQLException {
        real.close();
    }

    @SuppressWarnings("unchecked")
    private <T> T embrulhar(Class<T> tipo, T alvo) {
        InvocationHandler h = (p, metodo, args) -> interceptar(alvo, metodo, args);
        return (T) Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[] { tipo }, h);
    }

    private Object interceptar(Object alvo, Method metodo, Object[] args) throws Throwable {
        simularFalhasEAnotarFechamento(alvo, metodo, args);
        Object resultado;
        try {
            resultado = metodo.invoke(alvo, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
        if (resultado instanceof ResultSet) {
            resultSets.add((ResultSet) resultado);
        } else if (resultado instanceof Statement) {
            statements.add((Statement) resultado);
            if (metodo.getName().equals("prepareStatement")) {
                sqlPreparado.put(resultado, (String) args[0]);
            }
            Class<?> tipo = metodo.getReturnType();
            return embrulharStatement(tipo, (Statement) resultado);
        }
        return resultado;
    }

    private void simularFalhasEAnotarFechamento(Object alvo, Method metodo, Object[] args)
            throws SQLException {
        String nome = metodo.getName();
        if (alvo instanceof Connection) {
            if (nome.equals("close")) {
                fechouConexao = true;
            } else if (nome.equals("rollback") && falharNoRollback) {
                throw new SQLException("falha simulada no rollback");
            } else if (nome.equals("setAutoCommit") && falharAoReligarAutoCommit
                    && Boolean.TRUE.equals(args[0])) {
                throw new SQLException("falha simulada ao religar o autocommit");
            }
        } else if (alvo instanceof Statement && nome.startsWith("execute") && falharAoExecutarSqlCom != null) {
            String sql = args != null && args.length > 0 && args[0] instanceof String texto
                    ? texto : sqlPreparado.get(alvo);
            if (sql != null && sql.toUpperCase(Locale.ROOT).contains(falharAoExecutarSqlCom)) {
                throw new SQLException("falha simulada ao executar SQL");
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends Statement> T embrulharStatement(Class<?> tipo, Statement alvo) {
        return embrulhar((Class<T>) tipo, (T) alvo);
    }
}
