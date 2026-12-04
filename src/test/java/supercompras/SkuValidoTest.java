package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class SkuValidoTest {
    @Test
    public void skuAceitaValorValido() {
        Sku sku = new Sku("LEI-1234");

        assertEquals("LEI-1234", sku.valor());
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComMenosDeTresLetras() {
        new Sku("LE-1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComMaisDeTresLetras() {
        new Sku("LEIT-1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComMenosDeQuatroDigitos() {
        new Sku("LEI-123");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComMaisDeQuatroDigitos() {
        new Sku("LEI-12345");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComLetrasMinusculas() {
        new Sku("Lei-1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorSemHifen() {
        new Sku("LEI1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComSublinhado() {
        new Sku("LEI_1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComEspaco() {
        new Sku("LEI 1234");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorComQuebraDeLinha() {
        new Sku("LEI-1234\n");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorNulo() {
        new Sku(null);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void skuRejeitaValorVazio() {
        new Sku("");
    }
}