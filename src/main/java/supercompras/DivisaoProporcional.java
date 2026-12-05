package supercompras;

import java.math.BigInteger;
import java.util.Arrays;

/**
 * Repartição de centavos pelo método do maior resto (RN-07).
 *
 * <p>Função pura, sem estado e sem dependência de mercado ou banco. Recebe um
 * total em centavos, os pesos de cada participante e os identificadores (usados
 * apenas para desempatar) e devolve quanto cada um recebe, na mesma ordem dos
 * pesos de entrada.
 */
final class DivisaoProporcional {

    private DivisaoProporcional() {
    }

    static long[] repartir(long totalCentavos, long[] pesos, String[] ids) {
        if (pesos == null || ids == null) {
            throw new IllegalArgumentException("pesos e ids não podem ser nulos");
        }
        if (pesos.length != ids.length) {
            throw new IllegalArgumentException("pesos e ids devem ter o mesmo tamanho");
        }
        if (totalCentavos < 0) {
            throw new IllegalArgumentException("total não pode ser negativo");
        }

        int n = pesos.length;
        BigInteger somaPesos = BigInteger.ZERO;
        for (int i = 0; i < n; i++) {
            if (ids[i] == null) {
                throw new IllegalArgumentException("identificador não pode ser nulo");
            }
            if (pesos[i] < 0) {
                throw new IllegalArgumentException("peso não pode ser negativo");
            }
            somaPesos = somaPesos.add(BigInteger.valueOf(pesos[i]));
        }
        if (somaPesos.signum() == 0) {
            if (totalCentavos != 0) {
                throw new IllegalArgumentException("não há peso para repartir um total positivo");
            }
            return new long[n];
        }

        long[] partes = new long[n];
        BigInteger[] restos = new BigInteger[n];
        long somaPartes = 0;

        for (int i = 0; i < n; i++) {
            BigInteger produto = BigInteger.valueOf(totalCentavos)
                    .multiply(BigInteger.valueOf(pesos[i]));
            BigInteger[] quocienteEResto = produto.divideAndRemainder(somaPesos);
            partes[i] = quocienteEResto[0].longValueExact();
            restos[i] = quocienteEResto[1];
            somaPartes += partes[i];
        }

        long sobra = totalCentavos - somaPartes;

        Integer[] ordem = new Integer[n];
        for (int i = 0; i < n; i++) {
            ordem[i] = i;
        }
        Arrays.sort(ordem, (a, b) -> {
            int porResto = restos[b].compareTo(restos[a]);
            if (porResto != 0) {
                return porResto;
            }
            return ids[a].compareTo(ids[b]);
        });

        for (int k = 0; k < sobra; k++) {
            partes[ordem[k]]++;
        }

        return partes;
    }
}
