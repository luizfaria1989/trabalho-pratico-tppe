package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Conversões entre {@link BigDecimal} e centavos, sempre com duas casas
 * decimais e arredondamento {@link RoundingMode#HALF_EVEN} (RN-05 e RN-09).
 */
final class Dinheiro {

    private Dinheiro() {
    }

    /** Converte um valor monetário para centavos, arredondando para 2 casas. */
    static long emCentavos(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("valor não pode ser nulo");
        }
        return valor.setScale(2, RoundingMode.HALF_EVEN)
                .movePointRight(2)
                .longValueExact();
    }

    /** Converte centavos para um {@link BigDecimal} com escala exatamente 2. */
    static BigDecimal deCentavos(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }
}
