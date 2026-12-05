package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Cálculo puro do fracionamento (RN-07), sem mercado, banco ou estado.
 *
 * <p>Recebe o lote, os preços unitários do mercado vencedor e as listas dos
 * compradores. Devolve, para cada comprador, o valor de cada SKU que ele pediu,
 * o subtotal e o total dos itens do lote (antes do frete).
 */
final class Fracionador {

    private Fracionador() {
    }

    record Valores(
            Map<String, Map<String, BigDecimal>> porComprador,
            Map<String, BigDecimal> subtotais,
            BigDecimal totalItens) {
    }

    record Resultado(List<Pedido> pedidos, BigDecimal totalLote) {
    }

    record Fracionamento(
            Map<String, Map<String, BigDecimal>> valoresPorComprador,
            Map<String, BigDecimal> subtotais,
            Map<String, BigDecimal> fretes,
            BigDecimal totalLote) {
    }

    static Valores calcularValores(
            Map<String, Integer> lote,
            Map<String, BigDecimal> precos,
            Map<String, Map<String, Integer>> listas) {

        validar(lote, precos, listas);

        String[] compradores = listas.keySet().toArray(new String[0]);

        Map<String, Map<String, BigDecimal>> porComprador = new TreeMap<>();
        Map<String, Long> subtotaisEmCentavos = new TreeMap<>();
        for (String comprador : compradores) {
            porComprador.put(comprador, new TreeMap<>());
            subtotaisEmCentavos.put(comprador, 0L);
        }

        long totalItensEmCentavos = 0;

        for (Map.Entry<String, Integer> entradaLote : new TreeMap<>(lote).entrySet()) {
            String sku = entradaLote.getKey();
            int quantidadeLote = entradaLote.getValue();

            long linhaEmCentavos = Dinheiro.emCentavos(
                    precos.get(sku).multiply(BigDecimal.valueOf(quantidadeLote)));

            long[] pesos = new long[compradores.length];
            for (int i = 0; i < compradores.length; i++) {
                Integer quantidade = listas.get(compradores[i]).get(sku);
                pesos[i] = quantidade == null ? 0 : quantidade;
            }

            long[] partes = DivisaoProporcional.repartir(linhaEmCentavos, pesos, compradores);

            for (int i = 0; i < compradores.length; i++) {
                String comprador = compradores[i];
                if (listas.get(comprador).containsKey(sku)) {
                    porComprador.get(comprador).put(sku, Dinheiro.deCentavos(partes[i]));
                }
                subtotaisEmCentavos.merge(comprador, partes[i], Long::sum);
            }

            totalItensEmCentavos += linhaEmCentavos;
        }

        Map<String, BigDecimal> subtotais = new TreeMap<>();
        for (Map.Entry<String, Long> entrada : subtotaisEmCentavos.entrySet()) {
            subtotais.put(entrada.getKey(), Dinheiro.deCentavos(entrada.getValue()));
        }

        return new Valores(porComprador, subtotais, Dinheiro.deCentavos(totalItensEmCentavos));
    }

    static Fracionamento calcular(
            Map<String, Integer> lote,
            Map<String, BigDecimal> precos,
            Map<String, Map<String, Integer>> listas,
            BigDecimal frete) {

        if (lote == null || precos == null || listas == null) {
            throw new IllegalArgumentException("lote, preços e listas não podem ser nulos");
        }
        if (listas.isEmpty()) {
            return new Fracionamento(Map.of(), Map.of(), Map.of(), Dinheiro.deCentavos(0));
        }

        Valores valores = calcularValores(lote, precos, listas);

        String[] compradores = new TreeMap<>(listas).keySet().toArray(new String[0]);

        long[] pesosFrete = new long[compradores.length];
        for (int i = 0; i < compradores.length; i++) {
            pesosFrete[i] = Dinheiro.emCentavos(valores.subtotais().get(compradores[i]));
        }

        long freteEmCentavos = Dinheiro.emCentavos(frete);
        long[] partesFrete = DivisaoProporcional.repartir(freteEmCentavos, pesosFrete, compradores);

        Map<String, BigDecimal> fretes = new TreeMap<>();
        for (int i = 0; i < compradores.length; i++) {
            fretes.put(compradores[i], Dinheiro.deCentavos(partesFrete[i]));
        }

        BigDecimal totalLote = valores.totalItens().add(Dinheiro.deCentavos(freteEmCentavos));
        return new Fracionamento(valores.porComprador(), valores.subtotais(), fretes, totalLote);
    }

    static Resultado fracionar(
            Map<String, Integer> lote,
            Map<String, BigDecimal> precos,
            Map<String, Map<String, Integer>> listas,
            BigDecimal frete,
            String protocolo,
            String mercado) {

        if (protocolo == null || protocolo.isBlank()) {
            throw new IllegalArgumentException("protocolo inválido");
        }
        if (mercado == null || mercado.isBlank()) {
            throw new IllegalArgumentException("mercado inválido");
        }
        if (listas == null || listas.isEmpty()) {
            throw new IllegalArgumentException("não há compradores");
        }

        Fracionamento fracionamento = calcular(lote, precos, listas, frete);

        List<Pedido> pedidos = new ArrayList<>();
        for (String comprador : new TreeMap<>(listas).keySet()) {
            BigDecimal subtotal = fracionamento.subtotais().get(comprador);
            BigDecimal freteDoComprador = fracionamento.fretes().get(comprador);

            Pedido pedido = new Pedido();
            pedido.setId(protocolo + "-" + comprador);
            pedido.setCompradorId(comprador);
            pedido.setMercado(mercado);
            pedido.setProtocolo(protocolo);
            pedido.setItens(new TreeMap<>(listas.get(comprador)));
            pedido.setValoresPorSku(new TreeMap<>(fracionamento.valoresPorComprador().get(comprador)));
            pedido.setSubtotal(subtotal);
            pedido.setFrete(freteDoComprador);
            pedido.setTotal(subtotal.add(freteDoComprador));
            pedidos.add(pedido);
        }

        return new Resultado(List.copyOf(pedidos), fracionamento.totalLote());
    }

    private static void validar(
            Map<String, Integer> lote,
            Map<String, BigDecimal> precos,
            Map<String, Map<String, Integer>> listas) {

        if (lote == null || precos == null || listas == null) {
            throw new IllegalArgumentException("lote, preços e listas não podem ser nulos");
        }

        // Quantidade 0 é tolerada temporariamente: a barricada da RN-02 vai rejeitá-la
        // em receberLista. Negativa é rejeitada aqui.
        for (Map.Entry<String, Integer> entrada : lote.entrySet()) {
            if (entrada.getKey() == null || entrada.getValue() == null || entrada.getValue() < 0) {
                throw new IllegalArgumentException("lote inválido");
            }
            if (!precos.containsKey(entrada.getKey()) || precos.get(entrada.getKey()) == null) {
                throw new IllegalArgumentException("preço ausente para SKU do lote");
            }
        }

        for (Map.Entry<String, Map<String, Integer>> entrada : listas.entrySet()) {
            if (entrada.getKey() == null || entrada.getValue() == null) {
                throw new IllegalArgumentException("lista inválida");
            }
            for (Map.Entry<String, Integer> item : entrada.getValue().entrySet()) {
                if (item.getKey() == null || item.getValue() == null || item.getValue() < 0) {
                    throw new IllegalArgumentException("item de lista inválido");
                }
                if (!lote.containsKey(item.getKey())) {
                    throw new IllegalArgumentException("SKU da lista não está no lote");
                }
            }
        }
    }
}
