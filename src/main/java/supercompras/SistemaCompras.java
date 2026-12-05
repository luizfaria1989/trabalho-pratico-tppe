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
        List<Cotacao> cotacoes = cotarMercados(lote);
        if (cotacoes.isEmpty()) {
            throw new SemCotacaoValidaException("nenhum mercado devolveu cotação válida para o lote");
        }
        // compra, tentando da cotação mais barata para a mais cara
        Compra compra = comprarComFailOver(cotacoes, lote);
        Mercado vencedor = compra.cotacao().mercado();
        Map<String, BigDecimal> melhorPrecos = compra.cotacao().precos();
        String protocolo = compra.protocolo();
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

    /** Uma cotação de um mercado. A RN-08 percorre todas, da menor para a maior. */
    private record Cotacao(Mercado mercado, Map<String, BigDecimal> precos, double total) {
    }

    private List<Cotacao> cotarMercados(Map<String, Integer> lote) {
        List<Cotacao> cotacoes = new ArrayList<>();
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
            cotacoes.add(new Cotacao(m, precos, total));
        }
        // sort estável: em empate vence quem veio antes, como o legado
        cotacoes.sort(Comparator.comparingDouble(Cotacao::total));
        return cotacoes;
    }

    /** A cotação que aceitou a compra e o protocolo que ela devolveu. */
    private record Compra(Cotacao cotacao, String protocolo) {
    }

    private Compra comprarComFailOver(List<Cotacao> cotacoes, Map<String, Integer> lote) {
        for (Cotacao c : cotacoes) {
            try {
                String protocolo = c.mercado().comprar(lote, c.precos());
                if (protocolo == null || protocolo.isBlank()) {
                    continue; // sem protocolo não há comprovante: a compra não vale
                }
                return new Compra(c, protocolo);
            } catch (MercadoIndisponivelException | RuntimeException e) {
                // mercado recusou a compra: tenta o próximo da fila
            }
        }
        throw new CompraNaoRealizadaException("nenhum mercado aceitou a compra do lote");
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
