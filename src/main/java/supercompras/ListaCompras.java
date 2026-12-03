package supercompras;

import java.util.Map;

public final class ListaCompras {
    private ListaCompras() {

    }

    public static ListaCompras validar(Map<String, Integer> entrada) {
        if (entrada == null || entrada.isEmpty() || entrada.size() > 20) {
            throw new EntradaInvalidaException("Lista inválida");
        }

        return new ListaCompras();
    }
}