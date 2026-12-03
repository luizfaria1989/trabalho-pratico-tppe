package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class QuantidadeValidaTest {
    @Test
    public void quantidadeAceitaValorValido() {
        Quantidade quantidade = new Quantidade(1);

        assertEquals(1, quantidade.valor());
    }

    @Test(expected = EntradaInvalidaException.class)
    public void quantidadeRejeitaValorNegativo() {
        new Quantidade(-1);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void quantidadeRejeitaValorZero() {
        new Quantidade(0);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void quantidadeRejeitaValorMaiorQue999() {
        new Quantidade(1000);
    }
}