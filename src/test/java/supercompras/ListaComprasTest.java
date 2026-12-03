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
}