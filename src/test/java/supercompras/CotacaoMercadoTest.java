package supercompras;

import static org.junit.Assert.assertEquals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CotacaoMercadoTest {

    @Test
    public void rn04_deveDesqualificarMercadoQuandoCotacaoDevolvidaForNula() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoCotacaoNula = new MercadoFalso("MercadoCotacaoNula", eventos)
                .comCotacaoNula()
                .comFrete("0.00")
                .comProtocolo("PROT-NULO");
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-OK");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoCotacaoNula, mercadoValido),
                new RepositorioEmMemoria());

        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoValido", resultado.getMercadoVencedor());
        org.junit.Assert.assertFalse("Nao deve calcular frete de mercado com cotacao nula",
                eventos.contains("frete:MercadoCotacaoNula"));
    }
    
    @Test
    public void rn03_deveEntregarLoteAgregadoComoMapaImutavelAoMercado() {
        final boolean[] lancouUnsupported = { false, false, false };
        final List<Object> loteRecebido = new ArrayList<>();

        Mercado mercadoQueTentaAlterarLote = new Mercado() {
            @Override public String nome() { return "MercadoInvasivo"; }
            @Override public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                loteRecebido.add(Map.copyOf(itens));
                try {
                    itens.put("ARR-0001", 999);
                } catch (UnsupportedOperationException e) {
                    lancouUnsupported[0] = true;
                }
                return Map.of(
                        "ARR-0001", new BigDecimal("5.00"),
                        "FEI-0002", new BigDecimal("10.00"));
            }
            @Override public BigDecimal frete(Map<String, Integer> itens) {
                try {
                    itens.remove("ARR-0001");
                } catch (UnsupportedOperationException e) {
                    lancouUnsupported[1] = true;
                }
                return BigDecimal.ZERO;
            }
            @Override public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precos) {
                try {
                    itens.clear();
                } catch (UnsupportedOperationException e) {
                    lancouUnsupported[2] = true;
                }
                return "PROT-RN03";
            }
        };

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoQueTentaAlterarLote),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 2, "FEI-0002", 1));
        sistema.receberLista("bia", Map.of("ARR-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(Map.of("ARR-0001", 5, "FEI-0002", 1), loteRecebido.get(0));
        org.junit.Assert.assertTrue("Lote deve ser imutavel em cotarPrecosUnitarios", lancouUnsupported[0]);
        org.junit.Assert.assertTrue("Lote deve ser imutavel em frete", lancouUnsupported[1]);
        org.junit.Assert.assertTrue("Lote deve ser imutavel em comprar", lancouUnsupported[2]);
        assertEquals(0, new BigDecimal("35.00").compareTo(resultado.getTotalLote()));
    }

    @Test
    public void rn04_deveRegistrarDesqualificacaoEmLogDeUmaUnicaLinhaViaJavaUtilLogging() {
        List<String> mensagensLog = new ArrayList<>();
        java.util.logging.Logger logger = java.util.logging.Logger.getLogger(SistemaCompras.class.getName());
        java.util.logging.Handler handler = new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord record) {
                mensagensLog.add(record.getMessage());
            }
            @Override public void flush() {}
            @Override public void close() {}
        };
        logger.addHandler(handler);
        try {
            List<String> eventos = new ArrayList<>();
            MercadoFalso mercadoComQuebraDeLinha = new MercadoFalso("Mercado\nInjetado\r\nMalicioso", eventos)
                    .falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
            MercadoFalso mercadoPrecoInvalido = new MercadoFalso("MercadoPrecoZero", eventos)
                    .comPreco("ARR-0001", "0.00")
                    .comFrete("0.00");
            MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                    .comPreco("ARR-0001", "10.00")
                    .comFrete("0.00")
                    .comProtocolo("PROT-OK");

            SistemaCompras sistema = new SistemaCompras(
                    List.of(mercadoComQuebraDeLinha, mercadoPrecoInvalido, mercadoValido),
                    new RepositorioEmMemoria());
            sistema.receberLista("ana", Map.of("ARR-0001", 1));

            sistema.fecharRodada();

            assertEquals(2, mensagensLog.size());
            for (String msg : mensagensLog) {
                org.junit.Assert.assertFalse("Log deve ter uma unica linha: " + msg,
                        msg.contains("\n") || msg.contains("\r"));
            }
        } finally {
            logger.removeHandler(handler);
        }
    }

    @Test
    public void rn04_deveFazerCopiaDefensivaDoMapaDePrecosCotados() {
        List<String> eventos = new ArrayList<>();
        Map<String, BigDecimal> mapaMutavel = new java.util.HashMap<>();
        mapaMutavel.put("ARR-0001", new BigDecimal("5.00"));

        Mercado mercadoMutavel = new Mercado() {
            @Override public String nome() { return "MercadoMutavel"; }
            @Override public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return mapaMutavel;
            }
            @Override public BigDecimal frete(Map<String, Integer> itens) {
                mapaMutavel.put("ARR-0001", new BigDecimal("99.00"));
                return BigDecimal.ZERO;
            }
            @Override public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precos) {
                eventos.add("precoCompra:" + precos.get("ARR-0001"));
                return "PROT-MUT";
            }
        };

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoMutavel),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(List.of("precoCompra:5.00"), eventos);
        assertEquals(0, new BigDecimal("5.00").compareTo(resultado.getTotalLote()));
    }

    @Test
    public void rn04_deveDesqualificarMercadoComNomeNuloOuEmBranco() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso nomeEmBranco = new MercadoFalso("   ", eventos)
                .comPreco("ARR-0001", "1.00")
                .comFrete("0.00")
                .comProtocolo("PROT-001");
        MercadoFalso nomeNulo = new MercadoFalso(null, eventos)
                .comPreco("ARR-0001", "1.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-003");

        SistemaCompras sistema = new SistemaCompras(
                List.of(nomeEmBranco, nomeNulo, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoValido", resultado.getMercadoVencedor());
    }

    @Test
    public void rn04_deveDesqualificarMercadoComFreteNuloNegativoOuComFalha() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso freteNegativo = new MercadoFalso("FreteNegativo", eventos)
                .comPreco("ARR-0001", "1.00")
                .comFrete("-0.01")
                .comProtocolo("PROT-001");
        MercadoFalso falhaNoFrete = new MercadoFalso("FalhaNoFrete", eventos)
                .comPreco("ARR-0001", "1.00")
                .falhandoNoFrete(new MercadoIndisponivelException("frete indisponivel"))
                .comProtocolo("PROT-002");
        Mercado freteNulo = new Mercado() {
            @Override public String nome() { return "FreteNulo"; }
            @Override public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens) {
                return Map.of("ARR-0001", new BigDecimal("1.00"));
            }
            @Override public BigDecimal frete(Map<String, Integer> itens) { return null; }
            @Override public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precos) {
                return "PROT-003";
            }
        };
        MercadoFalso freteZeroValido = new MercadoFalso("FreteZeroValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-004");

        SistemaCompras sistema = new SistemaCompras(
                List.of(freteNegativo, falhaNoFrete, freteNulo, freteZeroValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteZeroValido", resultado.getMercadoVencedor());
    }

    @Test(expected = AssertionError.class)
    public void rn04_devePropagarErrorLancadoNoCalculoDeFrete() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso erroJvmNoFrete = new MercadoFalso("ErroJvmFrete", eventos)
                .comPreco("ARR-0001", "1.00")
                .falhandoNoFrete(new AssertionError("falha de JVM no frete"));
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(erroJvmNoFrete, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        sistema.fecharRodada();
    }

    @Test
    public void rn04_deveDesqualificarMercadoQuandoFaltarSkuDoLote() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoIncompleto = new MercadoFalso("MercadoIncompleto", eventos)
                .comPreco("ARR-0001", "1.00")
                .comFrete("0.00")
                .comProtocolo("PROT-001");
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comPreco("FEI-0002", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoIncompleto, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1, "FEI-0002", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoValido", resultado.getMercadoVencedor());
    }

    @Test(expected = AssertionError.class)
    public void rn04_devePropagarErrorLancadoPeloMercado() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoComErroJvm = new MercadoFalso("MercadoErroJvm", eventos)
                .falhandoAoCotar(new AssertionError("falha critica na JVM"));
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoComErroJvm, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        sistema.fecharRodada();
    }

    @Test
    public void rn04_deveDesqualificarMercadoComPrecoMenorQueUmCentavo() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoAbaixoMinimo = new MercadoFalso("MercadoAbaixoMinimo", eventos)
                .comPreco("ARR-0001", "0.009")
                .comFrete("0.00")
                .comProtocolo("PROT-001");
        MercadoFalso mercadoLimiteMinimo = new MercadoFalso("MercadoLimiteMinimo", eventos)
                .comPreco("ARR-0001", "0.01")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoAbaixoMinimo, mercadoLimiteMinimo),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoLimiteMinimo", resultado.getMercadoVencedor());
    }
}