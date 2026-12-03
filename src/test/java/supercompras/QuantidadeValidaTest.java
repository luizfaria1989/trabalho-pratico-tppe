package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class QuantidadeValidaTest {
    @Test
    public void quantidadeAceitaValorUm() {
        Quantidade quantidade = new Quantidade(1);

        assertEquals(1, quantidade.valor());
    }

    @Test
    public void quantidadeAceitaValor999() {
        Quantidade quantidade = new Quantidade(999);

        assertEquals(999, quantidade.valor());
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