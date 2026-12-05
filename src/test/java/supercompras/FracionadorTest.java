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

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaPrecoAusenteParaSkuDoLote() {
        Map<String, Integer> lote = quantidades("LEI-0001", 1);
        Map<String, BigDecimal> precos = precos("ARZ-0002", "1.00");
        Map<String, Map<String, Integer>> listas = new TreeMap<>();
        listas.put("ana", quantidades("LEI-0001", 1));

        Fracionador.calcularValores(lote, precos, listas);
    }
}
