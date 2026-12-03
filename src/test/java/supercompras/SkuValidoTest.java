package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class SkuValidoTest {
    @Test
    public void skuAceitaIdentificadorValido() {
        Sku sku = new Sku("LEI-1234");

        assertEquals("LEI-1234", sku.valor());
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComMenosDeTresLetras() {
        new Sku("LE-1234");
    }
}