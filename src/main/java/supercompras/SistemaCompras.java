package supercompras;

import java.math.BigDecimal;
import java.util.*;

/**
 * Compras coletivas de supermercado.
 * (código legado: funciona "na maioria dos casos")
 */
public class SistemaCompras {
    public List<Mercado> mercados;
    public PedidoRepositorio repo;
    public Map<String, Map<String, Integer>> listas = new LinkedHashMap<>();
    static int contador = 0;

    public SistemaCompras(List<Mercado> mercados, PedidoRepositorio repo) {
        this.mercados = mercados;
        this.repo = repo;
    }

    // recebe a lista de um comprador
    public void receberLista(String compradorId, Map<String, Integer> itens) {
        System.out.println("Recebendo lista de " + compradorId + " com itens " + itens);
        if (itens == null) {
            return;
        }
        listas.put(compradorId, itens);
    }

    // fecha a rodada: cota, compra e divide
    public ResultadoRodada fecharRodada() {
        contador++;
        // junta todas as listas
        Map<String, Integer> lote = agruparLote();
        // pede cotacao pra todo mundo
        Cotacao cotacao = cotarMercados(lote);
        Mercado vencedor = cotacao.vencedor();
        Map<String, BigDecimal> melhorPrecos = cotacao.melhorPrecos();
        // compra
        String protocolo = comprarNoVencedor(vencedor, lote, melhorPrecos);
        ResultadoRodada r = new ResultadoRodada();
        r.mercadoVencedor = vencedor.nome();
        r.protocolo = protocolo;
        BigDecimal freteLote = pedirFrete(vencedor, lote);
        // divide entre os compradores
        BigDecimal totalLote = fracionarESalvar(r, vencedor, lote, protocolo, melhorPrecos, freteLote);
        r.totalLote = totalLote;
        listas.clear();
        return r;
    }

    private Map<String, Integer> agruparLote() {
        Map<String, Integer> lote = new TreeMap<>();
        for (String c : listas.keySet()) {
            Map<String, Integer> l = listas.get(c);
            for (String sku : l.keySet()) {
                if (lote.containsKey(sku)) {
                    lote.put(sku, lote.get(sku) + l.get(sku));
                } else {
                    lote.put(sku, l.get(sku));
                }
            }
        }
        return lote;
    }

    // o trecho da cotação produz dois valores (vencedor e melhorPrecos), por isso volta neste record
    private record Cotacao(Mercado vencedor, Map<String, BigDecimal> melhorPrecos) {
    }

    private Cotacao cotarMercados(Map<String, Integer> lote) {
        Mercado vencedor = null;
        double melhorTotal = 999999999;
        Map<String, BigDecimal> melhorPrecos = null;
        for (Mercado m : mercados) {
            double total = 0;
            Map<String, BigDecimal> precos = null;
            try {
                precos = m.cotarPrecosUnitarios(lote);
                for (String sku : lote.keySet()) {
                    BigDecimal p = precos.get(sku);
                    if (p == null) {
                        total += 0;
                    } else {
                        total += p.doubleValue() * lote.get(sku);
                    }
                }
                // frete a gente soma depois
            } catch (Throwable t) {
                System.out.println("erro no mercado " + m.nome());
                continue;
            }
            if (total < melhorTotal) {
                melhorTotal = total;
                vencedor = m;
                melhorPrecos = precos;
            }
        }
        return new Cotacao(vencedor, melhorPrecos);
    }

    private String comprarNoVencedor(Mercado vencedor, Map<String, Integer> lote, Map<String, BigDecimal> melhorPrecos) {
        String protocolo = null;
        try {
            protocolo = vencedor.comprar(lote, melhorPrecos);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return protocolo;
    }

    private BigDecimal pedirFrete(Mercado vencedor, Map<String, Integer> lote) {
        BigDecimal freteLote = null;
        try {
            freteLote = vencedor.frete(lote);
        } catch (Exception e) {
        }
        return freteLote;
    }

    private BigDecimal fracionarESalvar(ResultadoRodada r, Mercado vencedor,
            Map<String, Integer> lote, String protocolo,
            Map<String, BigDecimal> melhorPrecos, BigDecimal freteLote) {
        Fracionador.Fracionamento f = Fracionador.calcular(lote, melhorPrecos, listas, freteLote);
        for (String c : new TreeMap<>(listas).keySet()) {
            Pedido p = new Pedido();
            p.setId(protocolo + "-" + c);
            p.setCompradorId(c);
            p.setMercado(vencedor.nome());
            p.setProtocolo(protocolo);
            p.setItens(listas.get(c));
            p.setValoresPorSku(f.valoresPorComprador().get(c));
            p.setSubtotal(f.subtotais().get(c));
            p.setFrete(f.fretes().get(c));
            p.setTotal(f.subtotais().get(c).add(f.fretes().get(c)));
            r.pedidos.add(p);
            repo.salvar(p);
        }
        return f.totalLote();
    }
}
