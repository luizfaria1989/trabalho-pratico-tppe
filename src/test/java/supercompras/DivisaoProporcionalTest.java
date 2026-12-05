package supercompras;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Testes da repartição de centavos pelo método do maior resto (RN-07).
 *
 * <p>A função é pura: recebe um total em centavos, os pesos e os identificadores
 * (usados só para desempatar) e devolve quanto cada participante recebe, na
 * mesma ordem dos pesos.
 */
public class DivisaoProporcionalTest {

    @Test
    public void reparteExemploDoEnunciado() {
        long[] partes = DivisaoProporcional.repartir(
                1000,
                new long[]{1, 2, 4},
                new String[]{"ana", "bia", "caio"});

        assertArrayEquals(new long[]{143, 286, 571}, partes);
    }

    @Test
    public void reparteValoresComRestosDiferentes() {
        long[] partes = DivisaoProporcional.repartir(
                10,
                new long[]{1, 2, 3},
                new String[]{"ana", "bia", "caio"});

        assertArrayEquals(new long[]{2, 3, 5}, partes);
    }

    @Test
    public void empateDeRestoVaiParaMenorIdentificador() {
        long[] partes = DivisaoProporcional.repartir(
                1,
                new long[]{1, 1, 1},
                new String[]{"caio", "ana", "bia"});

        assertArrayEquals(new long[]{0, 1, 0}, partes);
    }

    @Test
    public void empateDeRestoComDoisCentavos() {
        long[] partes = DivisaoProporcional.repartir(
                2,
                new long[]{1, 1, 1},
                new String[]{"caio", "ana", "bia"});

        assertArrayEquals(new long[]{0, 1, 1}, partes);
    }

    @Test
    public void somaDasPartesSempreIgualAoTotal() {
        long total = 997;
        long[] partes = DivisaoProporcional.repartir(
                total,
                new long[]{5, 7, 11, 13},
                new String[]{"ana", "bia", "caio", "duda"});

        assertArrayEquals(new long[]{138, 194, 305, 360}, partes);
        assertEquals(total, soma(partes));
    }

    @Test
    public void totalZeroDevolveTudoZero() {
        long[] partes = DivisaoProporcional.repartir(
                0,
                new long[]{1, 2, 3},
                new String[]{"ana", "bia", "caio"});

        assertArrayEquals(new long[]{0, 0, 0}, partes);
    }

    @Test
    public void umUnicoParticipanteRecebeTudo() {
        long[] partes = DivisaoProporcional.repartir(
                1234,
                new long[]{7},
                new String[]{"ana"});

        assertArrayEquals(new long[]{1234}, partes);
    }

    @Test
    public void pesoZeroRecebeZero() {
        long[] partes = DivisaoProporcional.repartir(
                10,
                new long[]{0, 1},
                new String[]{"ana", "bia"});

        assertArrayEquals(new long[]{0, 10}, partes);
    }

    @Test
    public void todosOsPesosZeroComTotalZeroDevolveTudoZero() {
        long[] partes = DivisaoProporcional.repartir(
                0,
                new long[]{0, 0, 0},
                new String[]{"ana", "bia", "caio"});

        assertArrayEquals(new long[]{0, 0, 0}, partes);
    }

    @Test(expected = IllegalArgumentException.class)
    public void todosOsPesosZeroComTotalPositivoFalha() {
        DivisaoProporcional.repartir(
                100,
                new long[]{0, 0, 0},
                new String[]{"ana", "bia", "caio"});
    }

    private static long soma(long[] valores) {
        long total = 0;
        for (long v : valores) {
            total += v;
        }
        return total;
    }
}
