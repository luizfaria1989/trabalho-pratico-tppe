package supercompras;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Dublê de teste: embrulha uma {@link Connection} real (H2) com um Proxy do JDK e
 * anota cada Statement, PreparedStatement e ResultSet aberto através dela.
 * Serve para observar o repositório JDBC sem alterá-lo: quantas consultas fez e
 * quantos recursos deixou abertos.
 */
final class ConexaoRastreada {

    private final Connection real;
    private final Connection proxy;
    private final List<Statement> statements = new ArrayList<>();
    private final List<ResultSet> resultSets = new ArrayList<>();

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
            Class<?> tipo = metodo.getReturnType();
            return embrulharStatement(tipo, (Statement) resultado);
        }
        return resultado;
    }

    @SuppressWarnings("unchecked")
    private <T extends Statement> T embrulharStatement(Class<?> tipo, Statement alvo) {
        return embrulhar((Class<T>) tipo, (T) alvo);
    }
}
