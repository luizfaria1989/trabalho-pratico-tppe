package supercompras;

import java.util.Map;

public final class ListaCompras {
    private ListaCompras() {

    }

    public static ListaCompras validar(Map<String, Integer> entrada) {
        validarEstrutura(entrada);
        validarItens(entrada);

        return new ListaCompras();
    }

    private static void validarEstrutura(Map<String, Integer> entrada) {
        if (entrada == null || entrada.isEmpty() || entrada.size() > 20) {
            throw new EntradaInvalidaException("Lista inválida");
        }
    }

    private static void validarItens(Map<String, Integer> entrada) {
        for (Map.Entry<String, Integer> item : entrada.entrySet()) {
            String codigoSku = item.getKey();
            Integer quantidade = item.getValue();

            if (codigoSku == null || quantidade == null) {
                throw new EntradaInvalidaException("Lista inválida");
            }

            new Sku(codigoSku);
            new Quantidade(quantidade);
        }
    }
}