package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class ListaComprasTest {
    @Test(expected = EntradaInvalidaException.class)
    public void listaRejeitaMapaNulo() {
        ListaCompras.validar(null);
    }
}