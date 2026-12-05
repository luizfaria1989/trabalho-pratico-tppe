package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static supercompras.CaracterizacaoReceberListaTest.lista;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.Test;

/**
 * RN-10: encerramento da rodada e falhas de persistência.
 */
public class EncerramentoRodadaTest {

    private final List<String> eventos = new ArrayList<>();
    private final RepositorioEmMemoria repo = new RepositorioEmMemoria(eventos);

    private MercadoFalso mercado(String nome) {
        return new MercadoFalso(nome, eventos);
    }

    private SistemaCompras sistema(MercadoFalso... mercados) {
        return new SistemaCompras(List.of(mercados), repo);
    }

    /** Sistema com um único mercado e três compradores: ana, bia e caio. */
    private SistemaCompras sistemaComTresCompradores(MercadoFalso m) {
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.receberLista("bia", lista("LEI-0001", 1));
        s.receberLista("caio", lista("LEI-0001", 1));
        return s;
    }

    /** Só as chamadas ao repositório, na ordem, sem os eventos do mercado. */
    private List<String> eventosDeSalvar() {
        List<String> salvamentos = new ArrayList<>();
        for (String e : eventos) {
            if (e.startsWith("salvar:")) {
                salvamentos.add(e);
            }
        }
        return salvamentos;
    }

    @Test
    public void falhaAoSalvarUmPedidoNaoImpedeOsDemais() {
        repo.falhandoNoSalvar(2, new PersistenciaException("banco caiu", null));
        SistemaCompras s = sistemaComTresCompradores(mercado("M").comPreco("LEI-0001", "1.00"));

        try {
            s.fecharRodada();
            fail("a falha ao salvar o pedido de bia deveria ser informada");
        } catch (PersistenciaException esperado) {
            // a falha é informada apenas depois de tentar salvar todos os pedidos
        }

        assertEquals(List.of("salvar:ana", "salvar:bia", "salvar:caio"), eventosDeSalvar());
        assertEquals(2, repo.salvos.size());
        assertEquals("ana", repo.salvos.get(0).getCompradorId());
        assertEquals("caio", repo.salvos.get(1).getCompradorId());
    }

    @Test
    public void falhaDePersistenciaInformaProtocoloEMercadoParaReconciliar() {
        // qualquer RuntimeException do repositório (não só PersistenciaException) deve ser embrulhada
        RuntimeException falhaDoBanco = new IllegalStateException("conexao perdida");
        repo.falhandoNoSalvar(1, falhaDoBanco);
        SistemaCompras s = sistemaComTresCompradores(
                mercado("Barato").comPreco("LEI-0001", "1.00").comProtocolo("P-42"));

        try {
            s.fecharRodada();
            fail("a falha de persistencia deveria ser informada");
        } catch (PersistenciaException e) {
            String mensagem = e.getMessage();
            assertTrue("mensagem sem o protocolo: " + mensagem, mensagem.contains("P-42"));
            assertTrue("mensagem sem o mercado: " + mensagem, mensagem.contains("Barato"));
            assertSame(falhaDoBanco, e.getCause());
        }
    }

    @Test
    public void demaisFalhasDePersistenciaFicamSuprimidas() {
        RuntimeException falhaDaAna = new PersistenciaException("falhou ana", null);
        RuntimeException falhaDoCaio = new PersistenciaException("falhou caio", null);
        repo.falhandoNoSalvar(1, falhaDaAna).falhandoNoSalvar(3, falhaDoCaio);
        SistemaCompras s = sistemaComTresCompradores(mercado("M").comPreco("LEI-0001", "1.00"));

        try {
            s.fecharRodada();
            fail("as falhas de persistencia deveriam ser informadas");
        } catch (PersistenciaException e) {
            assertSame("a causa deve ser a primeira falha", falhaDaAna, e.getCause());
            assertEquals(1, e.getSuppressed().length);
            assertSame("as falhas seguintes ficam suprimidas", falhaDoCaio, e.getSuppressed()[0]);
        }
        assertEquals(1, repo.salvos.size());
        assertEquals("bia", repo.salvos.get(0).getCompradorId());
    }

    @Test
    public void rodadaSeEncerraMesmoQuandoOSalvamentoFalha() {
        repo.falhandoNoSalvar(2, new PersistenciaException("banco caiu", null));
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistemaComTresCompradores(m);
        try {
            s.fecharRodada();
            fail("a falha de persistencia deveria ser informada");
        } catch (PersistenciaException esperado) {
            // a compra já foi confirmada no mercado
        }

        try {
            s.fecharRodada();
            fail("a rodada já foi encerrada: não há listas pendentes");
        } catch (IllegalStateException esperado) {
            // as listas foram consumidas pela compra confirmada
        }
        assertEquals("o lote nunca pode ser comprado duas vezes", 1, m.chamadasComprar);
    }

    @Test
    public void errorDoRepositorioPropagaSemSerEmbrulhado() {
        // Error é problema da JVM, não falha de persistência: não pode virar PersistenciaException
        Error erroDaJvm = new Error("falha da JVM simulada");
        repo.falhandoNoSalvar(1, erroDaJvm);
        SistemaCompras s = sistemaComTresCompradores(mercado("M").comPreco("LEI-0001", "1.00"));

        try {
            s.fecharRodada();
            fail("o Error deveria propagar");
        } catch (PersistenciaException e) {
            fail("o Error não pode ser embrulhado em PersistenciaException");
        } catch (Error e) {
            assertSame(erroDaJvm, e);
        }
    }

    @Test
    public void falhaDePersistenciaERegistradaEmLogDeUmaLinha() {
        List<LogRecord> registros = new ArrayList<>();
        Handler capturador = new Handler() {
            @Override public void publish(LogRecord registro) { registros.add(registro); }
            @Override public void flush() { }
            @Override public void close() { }
        };
        Logger raiz = Logger.getLogger("");
        raiz.addHandler(capturador);
        try {
            // nome e protocolo vêm do mercado: sistema externo, não confiável (RN-11)
            repo.falhandoNoSalvar(1, new PersistenciaException("banco caiu", null));
            SistemaCompras s = sistemaComTresCompradores(mercado("Mercado\nMalicioso")
                    .comPreco("LEI-0001", "1.00").comProtocolo("P-42\r\nFALSO"));
            try {
                s.fecharRodada();
                fail("a falha de persistencia deveria ser informada");
            } catch (PersistenciaException esperado) {
                // o log é feito antes de lançar
            }
        } finally {
            raiz.removeHandler(capturador);
        }

        boolean registrouAFalha = false;
        for (LogRecord r : registros) {
            String mensagem = String.valueOf(r.getMessage());
            assertFalse("log com quebra de linha: " + mensagem, mensagem.contains("\n") || mensagem.contains("\r"));
            if (r.getLevel().intValue() >= Level.WARNING.intValue() && mensagem.contains("P-42")) {
                registrouAFalha = true;
            }
        }
        assertTrue("a falha de persistencia deveria ser registrada em WARNING com o protocolo", registrouAFalha);
    }

    // ---------------------------------------------------------------- blindagem: mercado hostil

    @Test
    public void mercadoQueMudaDeNomeNaoGeraPedidosInconsistentes() {
        // mercado hostil: responde "Volatil" na cotação e outro nome em qualquer chamada seguinte
        MercadoFalso volatil = new MercadoFalso("Volatil", eventos) {
            private int chamadasNome;

            @Override
            public String nome() {
                chamadasNome++;
                return chamadasNome == 1 ? super.nome() : "Impostor";
            }
        }.comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistemaComTresCompradores(volatil);

        ResultadoRodada r = s.fecharRodada();

        assertEquals("Volatil", r.getMercadoVencedor());
        for (Pedido p : r.getPedidos()) {
            assertEquals("pedido de " + p.getCompradorId(), "Volatil", p.getMercado());
        }
    }

    // ---------------------------------------------------------------- regressão da RN-08
    // Garantem que consumir as listas na compra confirmada não as consome quando a compra falha.

    @Test
    public void listasContinuamPendentesQuandoNenhumMercadoTemCotacaoValida() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00")
                .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        try {
            s.fecharRodada();
            fail("sem cotacao valida a rodada deveria falhar");
        } catch (SemCotacaoValidaException esperado) {
            // nenhuma compra foi feita
        }

        m.falhandoAoCotar(null); // o mercado volta ao ar
        ResultadoRodada r = s.fecharRodada();

        assertEquals("ana", r.getPedidos().get(0).getCompradorId());
    }

    @Test
    public void listasContinuamPendentesQuandoNenhumMercadoAceitaACompra() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("recusou"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        try {
            s.fecharRodada();
            fail("sem compra aceita a rodada deveria falhar");
        } catch (CompraNaoRealizadaException esperado) {
            // nenhuma compra foi confirmada
        }

        m.falhandoAoComprar(null); // o mercado volta a aceitar
        ResultadoRodada r = s.fecharRodada();

        assertEquals("ana", r.getPedidos().get(0).getCompradorId());
    }
}
