package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

/**
 * Testes do cálculo de valores por SKU e subtotais (RN-07, primeira parte).
 */
public class FracionadorTest {

    private static Map<String, Integer> quantidades(Object... pares) {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put((String) pares[i], (Integer) pares[i + 1]);
        }
        return mapa;
    }

    private static Map<String, BigDecimal> precos(Object... pares) {
        Map<String, BigDecimal> mapa = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            mapa.put((String) pares[i], new BigDecimal((String) pares[i + 1]));
        }
        return mapa;
    }

    @Test
    public void reparteCadaSkuProporcionalmenteAQuantidadePedida() {
        Map<String, Integer> lote = quantidades("LEI-0001", 5, "ARZ-0002", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "2.50", "ARZ-0002", "10.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 2, "ARZ-0002", 1));
        listas.put("bia", quantidades("LEI-0001", 3));

        Fracionador.Valores valores = Fracionador.calcularValores(lote, precos, listas);

        assertEquals(new BigDecimal("5.00"), valores.porComprador().get("ana").get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), valores.porComprador().get("ana").get("ARZ-0002"));
        assertEquals(new BigDecimal("7.50"), valores.porComprador().get("bia").get("LEI-0001"));
        assertFalse(valores.porComprador().get("bia").containsKey("ARZ-0002"));

        assertEquals(new BigDecimal("15.00"), valores.subtotais().get("ana"));
        assertEquals(new BigDecimal("7.50"), valores.subtotais().get("bia"));
        assertEquals(new BigDecimal("22.50"), valores.totalItens());
    }

    @Test
    public void somaDosValoresDeCadaSkuIgualALinhaDoLote() {
        Map<String, Integer> lote = quantidades("LEI-0001", 3);
        Map<String, BigDecimal> precos = precos("LEI-0001", "0.333");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));
        listas.put("bia", quantidades("LEI-0001", 1));
        listas.put("caio", quantidades("LEI-0001", 1));

        Fracionador.Valores valores = Fracionador.calcularValores(lote, precos, listas);

        assertEquals(new BigDecimal("0.34"), valores.porComprador().get("ana").get("LEI-0001"));
        assertEquals(new BigDecimal("0.33"), valores.porComprador().get("bia").get("LEI-0001"));
        assertEquals(new BigDecimal("0.33"), valores.porComprador().get("caio").get("LEI-0001"));
        assertEquals(new BigDecimal("1.00"), valores.totalItens());

        BigDecimal somaDosSubtotais = valores.subtotais().get("ana")
                .add(valores.subtotais().get("bia"))
                .add(valores.subtotais().get("caio"));
        assertEquals(new BigDecimal("1.00"), somaDosSubtotais);
    }

    @Test
    public void calculaSubtotalComoSomaDosValoresPorSku() {
        Map<String, Integer> lote = quantidades("LEI-0001", 2, "ARZ-0002", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00", "ARZ-0002", "4.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 2, "ARZ-0002", 1));

        Fracionador.Valores valores = Fracionador.calcularValores(lote, precos, listas);

        assertEquals(new BigDecimal("2.00"), valores.porComprador().get("ana").get("LEI-0001"));
        assertEquals(new BigDecimal("4.00"), valores.porComprador().get("ana").get("ARZ-0002"));
        assertEquals(new BigDecimal("6.00"), valores.subtotais().get("ana"));
        assertEquals(new BigDecimal("6.00"), valores.totalItens());
    }

    @Test
    public void linhaDoLoteArredondaAntesDeRepartir() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "0.015");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.Valores valores = Fracionador.calcularValores(lote, precos, listas);

        assertEquals(new BigDecimal("0.02"), valores.porComprador().get("ana").get("LEI-0001"));
        assertEquals(new BigDecimal("0.02"), valores.totalItens());
    }

    @Test
    public void quantidadeZeroProduzValorZero() {
        Map<String, Integer> lote = quantidades("LEI-0001", 0, "ARZ-0002", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "2.50", "ARZ-0002", "10.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 0, "ARZ-0002", 1));

        Fracionador.Valores valores = Fracionador.calcularValores(lote, precos, listas);

        assertEquals(new BigDecimal("0.00"), valores.porComprador().get("ana").get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), valores.porComprador().get("ana").get("ARZ-0002"));
        assertEquals(new BigDecimal("10.00"), valores.subtotais().get("ana"));
        assertEquals(new BigDecimal("10.00"), valores.totalItens());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaPrecoAusenteParaSkuDoLote() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("ARZ-0002", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.calcularValores(lote, precos, listas);
    }

    @Test
    public void reparteFreteProporcionalAoSubtotal() {
        Map<String, Integer> lote = quantidades("LEI-0001", 5, "ARZ-0002", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "2.50", "ARZ-0002", "10.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 2, "ARZ-0002", 1));
        listas.put("bia", quantidades("LEI-0001", 3));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("9.00"), "P-42", "Barato");

        assertEquals(new BigDecimal("31.50"), resultado.totalLote());
        assertEquals(2, resultado.pedidos().size());

        Pedido ana = resultado.pedidos().get(0);
        assertEquals("P-42-ana", ana.getId());
        assertEquals("ana", ana.getCompradorId());
        assertEquals("Barato", ana.getMercado());
        assertEquals("P-42", ana.getProtocolo());
        assertEquals(new BigDecimal("5.00"), ana.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), ana.getValoresPorSku().get("ARZ-0002"));
        assertEquals(new BigDecimal("15.00"), ana.getSubtotal());
        assertEquals(new BigDecimal("6.00"), ana.getFrete());
        assertEquals(new BigDecimal("21.00"), ana.getTotal());

        Pedido bia = resultado.pedidos().get(1);
        assertEquals("P-42-bia", bia.getId());
        assertEquals(new BigDecimal("7.50"), bia.getSubtotal());
        assertEquals(new BigDecimal("3.00"), bia.getFrete());
        assertEquals(new BigDecimal("10.50"), bia.getTotal());
    }

    @Test
    public void empateDeFreteVaiParaMenorIdentificador() {
        Map<String, Integer> lote = quantidades("LEI-0001", 2);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));
        listas.put("bia", quantidades("LEI-0001", 1));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("0.01"), "P-1", "M");

        assertEquals(new BigDecimal("2.01"), resultado.totalLote());
        assertEquals(new BigDecimal("0.01"), resultado.pedidos().get(0).getFrete());
        assertEquals(new BigDecimal("0.00"), resultado.pedidos().get(1).getFrete());
        assertEquals(new BigDecimal("1.01"), resultado.pedidos().get(0).getTotal());
        assertEquals(new BigDecimal("1.00"), resultado.pedidos().get(1).getTotal());
    }

    @Test
    public void somaDosTotaisDosPedidosIgualAoTotalLote() {
        Map<String, Integer> lote = quantidades("LEI-0001", 3);
        Map<String, BigDecimal> precos = precos("LEI-0001", "0.333");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));
        listas.put("bia", quantidades("LEI-0001", 1));
        listas.put("caio", quantidades("LEI-0001", 1));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("10.00"), "P-1", "M");

        assertEquals(new BigDecimal("11.00"), resultado.totalLote());

        BigDecimal somaTotais = BigDecimal.ZERO;
        BigDecimal somaFretes = BigDecimal.ZERO;
        for (Pedido pedido : resultado.pedidos()) {
            somaTotais = somaTotais.add(pedido.getTotal());
            somaFretes = somaFretes.add(pedido.getFrete());
        }

        assertEquals(new BigDecimal("11.00"), somaTotais);
        assertEquals(new BigDecimal("10.00"), somaFretes);
        assertEquals(new BigDecimal("3.74"), resultado.pedidos().get(0).getTotal());
        assertEquals(new BigDecimal("3.63"), resultado.pedidos().get(1).getTotal());
        assertEquals(new BigDecimal("3.63"), resultado.pedidos().get(2).getTotal());
    }

    @Test
    public void freteZeroNaoAlteraOsTotais() {
        Map<String, Integer> lote = quantidades("LEI-0001", 2);
        Map<String, BigDecimal> precos = precos("LEI-0001", "2.50");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));
        listas.put("bia", quantidades("LEI-0001", 1));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("0.00"), "P-1", "M");

        assertEquals(new BigDecimal("5.00"), resultado.totalLote());
        for (Pedido pedido : resultado.pedidos()) {
            assertEquals(new BigDecimal("2.50"), pedido.getSubtotal());
            assertEquals(new BigDecimal("0.00"), pedido.getFrete());
            assertEquals(new BigDecimal("2.50"), pedido.getTotal());
        }
    }

    @Test
    public void montaPedidoComIdProtocoloEMercado() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("0.00"), "P-7", "Mercado X");

        Pedido pedido = resultado.pedidos().get(0);
        assertEquals("P-7-ana", pedido.getId());
        assertEquals("ana", pedido.getCompradorId());
        assertEquals("Mercado X", pedido.getMercado());
        assertEquals("P-7", pedido.getProtocolo());
        assertEquals(quantidades("LEI-0001", 1), pedido.getItens());
    }

    @Test
    public void pedidosSaemOrdenadosPorComprador() {
        Map<String, Integer> lote = quantidades("LEI-0001", 2);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
        listas.put("zeca", quantidades("LEI-0001", 1));
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("0.00"), "P-1", "M");

        assertEquals("ana", resultado.pedidos().get(0).getCompradorId());
        assertEquals("zeca", resultado.pedidos().get(1).getCompradorId());
    }

    @Test
    public void copiaOsItensDoComprador() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        Map<String, Integer> itensDaAna = quantidades("LEI-0001", 1);
        listas.put("ana", itensDaAna);

        Fracionador.Resultado resultado = Fracionador.fracionar(
                lote, precos, listas, new BigDecimal("0.00"), "P-1", "M");

        itensDaAna.put("ARZ-0002", 5);

        assertFalse(resultado.pedidos().get(0).getItens().containsKey("ARZ-0002"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaFreteNegativo() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.fracionar(lote, precos, listas, new BigDecimal("-0.01"), "P-1", "M");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaProtocoloEmBranco() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("LEI-0001", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.fracionar(lote, precos, listas, new BigDecimal("0.00"), "  ", "M");
    }
}
