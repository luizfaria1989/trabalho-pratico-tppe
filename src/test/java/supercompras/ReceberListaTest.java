package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.Test;

/** Testes de integração da barricada de entrada (RN-01 e RN-02) em {@link SistemaCompras#receberLista}. */
public class ReceberListaTest {

    private final List<String> eventos = new ArrayList<>();
    private final MercadoFalso mercado = new MercadoFalso("M", eventos)
            .comPreco("LEI-0001", "1.00")
            .comPreco("ARZ-0002", "1.00");
    private final RepositorioEmMemoria repo = new RepositorioEmMemoria(eventos);
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);

    private static Map<String, Integer> lista(Object... skuQuantidade) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < skuQuantidade.length; i += 2) {
            m.put((String) skuQuantidade[i], (Integer) skuQuantidade[i + 1]);
        }
        return m;
    }

    @Test
    public void rn01_aceitaIdentificadorValido() {
        sistema.receberLista("ana.silva-01", lista("LEI-0001", 2));

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals("ana.silva-01", r.getPedidos().get(0).getCompradorId());
    }

    @Test
    public void rn01_rejeitaIdentificadorInvalidoSemVazarValorNemDeixarRastro() {
        sistema.receberLista("bia", lista("LEI-0001", 1));
        String idHostil = "Ana Maria\n";

        try {
            sistema.receberLista(idHostil, lista("ARZ-0002", 5));
            fail("identificador invalido deveria lancar EntradaInvalidaException");
        } catch (EntradaInvalidaException e) {
            assertFalse(e.getMessage().contains("Ana"));
        }

        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(1, r.getPedidos().size());
        assertEquals("bia", r.getPedidos().get(0).getCompradorId());
        assertFalse(mercado.lotesCotados.get(0).containsKey("ARZ-0002"));
    }

    @Test(expected = EntradaInvalidaException.class)
    public void rn02_rejeitaMapaNulo() {
        sistema.receberLista("ana", null);
    }

    @Test
    public void rn02_rejeitaListaInvalidaMantendoIdentificadorLivreESemVazarSku() {
        String skuHostil = "DROP-TABLE-0001";
        try {
            sistema.receberLista("ana", lista(skuHostil, 1));
            fail("sku invalido deveria ser recusado");
        } catch (EntradaInvalidaException e) {
            assertFalse(e.getMessage().contains(skuHostil));
        }

        try {
            sistema.receberLista("ana", lista("LEI-0001", 0));
            fail("quantidade zero deveria ser recusada");
        } catch (EntradaInvalidaException esperado) {
        }

        sistema.receberLista("ana", lista("LEI-0001", 2));
        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(lista("LEI-0001", 2), r.getPedidos().get(0).getItens());
    }

    @Test
    public void rn02_rejeitaSegundaListaNaMesmaRodadaEPermiteEmNovaRodada() {
        sistema.receberLista("ana", lista("LEI-0001", 2));

        try {
            sistema.receberLista("ana", lista("ARZ-0002", 5));
            fail("segunda lista do mesmo comprador na mesma rodada deveria falhar");
        } catch (EntradaInvalidaException e) {
            assertFalse(e.getMessage().contains("ana"));
        }

        ResultadoRodada r1 = sistema.fecharRodada();
        assertEquals(lista("LEI-0001", 2), r1.getPedidos().get(0).getItens());

        sistema.receberLista("ana", lista("ARZ-0002", 3));
        ResultadoRodada r2 = sistema.fecharRodada();
        assertEquals(lista("ARZ-0002", 3), r2.getPedidos().get(0).getItens());
    }

    @Test
    public void rn02_copiaDefensivaProtegeContraAlteracaoPosterior() {
        Map<String, Integer> itens = lista("LEI-0001", 2);
        sistema.receberLista("ana", itens);

        itens.put("LEI-0001", 7);
        itens.put("ARZ-0002", 9);
        ResultadoRodada r = sistema.fecharRodada();

        assertEquals(Integer.valueOf(2), mercado.lotesCotados.get(0).get("LEI-0001"));
        assertFalse(mercado.lotesCotados.get(0).containsKey("ARZ-0002"));
        assertEquals(lista("LEI-0001", 2), r.getPedidos().get(0).getItens());
    }

    @Test
    public void rn02_garanteOQueFoiValidadoDianteDeMapaMaliciosoEHostil() {
        Map<String, Integer> hostil = new AbstractMap<>() {
            @Override
            public Set<Entry<String, Integer>> entrySet() {
                throw new ConcurrentModificationException("detalhe-interno");
            }
        };
        try {
            sistema.receberLista("ana", hostil);
            fail("mapa que lanca RuntimeException deveria virar EntradaInvalidaException");
        } catch (EntradaInvalidaException e) {
            assertFalse(e.getMessage().contains("detalhe-interno"));
        }

        Map<String, Integer> malicioso = new AbstractMap<>() {
            private int leituras = 0;

            @Override
            public int size() {
                return 1;
            }

            @Override
            public boolean isEmpty() {
                return false;
            }

            @Override
            public Set<Entry<String, Integer>> entrySet() {
                leituras++;
                return (leituras == 1 ? Map.of("LEI-0001", 2) : Map.of("LEI-0001", 9999)).entrySet();
            }
        };

        sistema.receberLista("ana", malicioso);
        ResultadoRodada r = sistema.fecharRodada();
        assertEquals(lista("LEI-0001", 2), r.getPedidos().get(0).getItens());
    }

    @Test(expected = AssertionError.class)
    public void rn02_propagaErrorDoMapaDeEntrada() {
        Map<String, Integer> erroJvm = new AbstractMap<>() {
            @Override
            public Set<Entry<String, Integer>> entrySet() {
                throw new AssertionError("erro grave na JVM");
            }
        };
        sistema.receberLista("ana", erroJvm);
    }

    @Test
    public void rn02_rejeicaoRegistraLogWarningEmUmaLinhaSemEntradaBruta() {
        List<LogRecord> registros = new ArrayList<>();
        Logger raiz = Logger.getLogger("");
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                registros.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        raiz.addHandler(handler);
        try {
            try {
                sistema.receberLista("Atacante\nFalso", lista("LEI-0001", 1));
                fail("identificador invalido deveria falhar");
            } catch (EntradaInvalidaException esperado) {
            }
            try {
                sistema.receberLista("ana", lista("SKU-ATAQUE\nFALSO", 1));
                fail("sku invalido deveria falhar");
            } catch (EntradaInvalidaException esperado) {
            }

            assertEquals(2, registros.size());
            for (LogRecord r : registros) {
                assertTrue(r.getLevel().intValue() >= Level.WARNING.intValue());
                String msg = r.getMessage();
                assertFalse(msg.contains("\n") || msg.contains("\r"));
                assertFalse(msg.contains("Atacante") || msg.contains("SKU-ATAQUE"));
            }
        } finally {
            raiz.removeHandler(handler);
        }
    }
}
