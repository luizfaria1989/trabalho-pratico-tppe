package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

import java.util.Map;

public class ListaComprasTest {
    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaMapaNulo() {
        ListaCompras.validar(null);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaMapaVazio() {
        ListaCompras.validar(Map.of());
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaMapaComMaisDeVinteItens() {
        Map<String, Integer> mapa = Map.ofEntries(
                Map.entry("LEI-1234", 1),
                Map.entry("LEI-1235", 2),
                Map.entry("LEI-1236", 3),
                Map.entry("LEI-1237", 4),
                Map.entry("LEI-1238", 5),
                Map.entry("LEI-1239", 6),
                Map.entry("LEI-1240", 7),
                Map.entry("LEI-1241", 8),
                Map.entry("LEI-1242", 9),
                Map.entry("LEI-1243", 10),
                Map.entry("LEI-1244", 11),
                Map.entry("LEI-1245", 12),
                Map.entry("LEI-1246", 13),
                Map.entry("LEI-1247", 14),
                Map.entry("LEI-1248", 15),
                Map.entry("LEI-1249", 16),
                Map.entry("LEI-1250", 17),
                Map.entry("LEI-1251", 18),
                Map.entry("LEI-1252", 19),
                Map.entry("LEI-1253", 20),
                Map.entry("LEI-1254", 21)
        );

        ListaCompras.validar(mapa);
    }

    @Test
    public void listaAceitaMapaComVinteItens() {
        Map<String, Integer> mapa = Map.ofEntries(
                Map.entry("LEI-1234", 1),
                Map.entry("LEI-1235", 2),
                Map.entry("LEI-1236", 3),
                Map.entry("LEI-1237", 4),
                Map.entry("LEI-1238", 5),
                Map.entry("LEI-1239", 6),
                Map.entry("LEI-1240", 7),
                Map.entry("LEI-1241", 8),
                Map.entry("LEI-1242", 9),
                Map.entry("LEI-1243", 10),
                Map.entry("LEI-1244", 11),
                Map.entry("LEI-1245", 12),
                Map.entry("LEI-1246", 13),
                Map.entry("LEI-1247", 14),
                Map.entry("LEI-1248", 15),
                Map.entry("LEI-1249", 16),
                Map.entry("LEI-1250", 17),
                Map.entry("LEI-1251", 18),
                Map.entry("LEI-1252", 19),
                Map.entry("LEI-1253", 20)
        );

        ListaCompras.validar(mapa);
    }

    @Test
    public void listaAceitaMapaComUmItem() {
        Map<String, Integer> mapa = Map.ofEntries(
                Map.entry("LEI-1234", 1)
        );

        ListaCompras.validar(mapa);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaChaveNula() {
        Map<String, Integer> mapa = new java.util.HashMap<>();
        mapa.put(null, 1);

        ListaCompras.validar(mapa);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaValorNulo() {
        Map<String, Integer> mapa = new java.util.HashMap<>();
        mapa.put("LEI-1234", null);

        ListaCompras.validar(mapa);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaSkuInvalido() {
        ListaCompras.validar(Map.of("lei-1234", 1));
    }

    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaQuantidadeInvalida() {
        ListaCompras.validar(Map.of("LEI-1234", 1000));
    }
}