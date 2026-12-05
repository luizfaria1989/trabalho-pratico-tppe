package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;

import org.junit.Test;

/**
 * Testes das conversões de dinheiro (RN-05 e RN-09).
 */
public class DinheiroTest {

    @Test
    public void converteParaCentavos() {
        assertEquals(250, Dinheiro.emCentavos(new BigDecimal("2.50")));
    }

    @Test
    public void converteDeCentavosComEscalaDois() {
        BigDecimal valor = Dinheiro.deCentavos(250);

        assertEquals(new BigDecimal("2.50"), valor);
        assertEquals(2, valor.scale());
    }

    @Test
    public void arredondaComHalfEven() {
        assertEquals(0, Dinheiro.emCentavos(new BigDecimal("0.005")));
        assertEquals(2, Dinheiro.emCentavos(new BigDecimal("0.015")));
        assertEquals(2, Dinheiro.emCentavos(new BigDecimal("0.025")));
        assertEquals(4, Dinheiro.emCentavos(new BigDecimal("0.035")));
    }

    @Test
    public void arredondaProdutoDePrecoPorQuantidade() {
        BigDecimal linha = new BigDecimal("0.333").multiply(BigDecimal.valueOf(3));

        assertEquals(100, Dinheiro.emCentavos(linha));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaValorNulo() {
        Dinheiro.emCentavos(null);
    }
}
