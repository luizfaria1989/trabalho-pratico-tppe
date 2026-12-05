package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.fail;
import static supercompras.CaracterizacaoReceberListaTest.lista;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * TESTES DE CARACTERIZAÇÃO de {@link SistemaCompras#fecharRodada}.
 *
 * <p>Eles registram o que o legado faz HOJE, bugs incluídos (frete fora da escolha, SKU
 * ausente valendo zero, {@code double} para dinheiro, frete dividido em partes iguais,
 * ausência de fail-over etc.). São a rede de segurança da separação do método
 * {@code fecharRodada()}: uma extração só é aceita se todos continuam verdes.
 *
 * <p>Quando uma dupla corrigir uma regra com TDD, o teste correspondente aqui deve ser
 * alterado num commit {@code test:} ou {@code fix:}, nunca num {@code refactor:}.
 */
public class CaracterizacaoFecharRodadaTest {

    private final List<String> eventos = new ArrayList<>();
    private final RepositorioEmMemoria repo = new RepositorioEmMemoria(eventos);

    private MercadoFalso mercado(String nome) {
        return new MercadoFalso(nome, eventos);
    }

    private SistemaCompras sistema(MercadoFalso... mercados) {
        return new SistemaCompras(List.of(mercados), repo);
    }

    // ---------------------------------------------------------------- lote

    @Test
    public void legadoSomaAsQuantidadesDeTodasAsListasNoLote() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00").comPreco("ARZ-0002", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 2, "ARZ-0002", 1));
        s.receberLista("bia", lista("LEI-0001", 3));

        s.fecharRodada();

        assertEquals(lista("ARZ-0002", 1, "LEI-0001", 5), m.lotesCotados.get(0));
    }

    @Test
    public void legadoEntregaOMesmoLoteMutavelParaCotacaoECompra() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 2));

        s.fecharRodada();

        assertSame(m.lotesCotados.get(0), m.loteComprado);
        m.loteComprado.put("XXX-9999", 1); // não lança: o lote é mutável
    }

    // ---------------------------------------------------------------- cotação

    @Test
    public void legadoEscolheOMenorTotalDosItensIgnorandoOFrete() {
        MercadoFalso a = mercado("A").comPreco("LEI-0001", "2.00").comFrete("100.00");
        MercadoFalso b = mercado("B").comPreco("LEI-0001", "2.10").comFrete("0.00");
        SistemaCompras s = sistema(a, b);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("A", r.getMercadoVencedor());
        assertEquals(1, a.chamadasComprar);
        assertEquals(0, b.chamadasComprar);
    }

    @Test
    public void legadoEmEmpateVenceOPrimeiroDaLista() {
        MercadoFalso z = mercado("Z").comPreco("LEI-0001", "2.00");
        MercadoFalso a = mercado("A").comPreco("LEI-0001", "2.00");
        SistemaCompras s = sistema(z, a);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Z", s.fecharRodada().getMercadoVencedor());
    }

    @Test
    public void skuAusenteFalhaAoFracionar() {
        MercadoFalso semItem = mercado("SemItem").comPreco("LEI-0001", "5.00");
        MercadoFalso completo = mercado("Completo").comPreco("LEI-0001", "5.00").comPreco("ARZ-0002", "1.00");
        SistemaCompras s = sistema(completo, semItem);
        s.receberLista("ana", lista("LEI-0001", 1, "ARZ-0002", 1));

        try {
            s.fecharRodada();
            fail("o fracionamento deveria falhar sem preço para ARZ-0002");
        } catch (IllegalArgumentException esperado) {
            // o vencedor (SemItem) não tem preço para ARZ-0002; a RN-04 vai desqualificá-lo antes
        }
        assertEquals(1, semItem.chamadasComprar);
        assertEquals(0, completo.chamadasComprar);
    }

    @Test
    public void legadoDesqualificaMercadoQueLancaExcecaoNaCotacao() {
        MercadoFalso fora = mercado("Fora").falhandoAoCotar(new MercadoIndisponivelException("fora do ar"));
        MercadoFalso bug = mercado("Bug").falhandoAoCotar(new IllegalStateException("bug"));
        MercadoFalso ok = mercado("Ok").comPreco("LEI-0001", "9.00");
        SistemaCompras s = sistema(fora, bug, ok);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Ok", s.fecharRodada().getMercadoVencedor());
    }

    @Test
    public void legadoEngoleErrorDaCotacao() {
        MercadoFalso quebrado = mercado("Quebrado").falhandoAoCotar(new StackOverflowError());
        MercadoFalso ok = mercado("Ok").comPreco("LEI-0001", "9.00");
        SistemaCompras s = sistema(quebrado, ok);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Ok", s.fecharRodada().getMercadoVencedor());
    }

    @Test
    public void legadoDesqualificaMercadoComCotacaoNula() {
        MercadoFalso nulo = mercado("Nulo").comCotacaoNula();
        MercadoFalso ok = mercado("Ok").comPreco("LEI-0001", "9.00");
        SistemaCompras s = sistema(nulo, ok);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Ok", s.fecharRodada().getMercadoVencedor());
    }

    @Test(expected = NullPointerException.class)
    public void legadoSemNenhumaCotacaoValidaLancaNullPointerException() {
        SistemaCompras s = sistema(mercado("Fora").falhandoAoCotar(new MercadoIndisponivelException("x")));
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();
    }

    @Test
    public void legadoCotaCadaMercadoUmaUnicaVez() {
        MercadoFalso a = mercado("A").comPreco("LEI-0001", "1.00");
        MercadoFalso b = mercado("B").comPreco("LEI-0001", "2.00");
        SistemaCompras s = sistema(a, b);
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();

        assertEquals(1, a.lotesCotados.size());
        assertEquals(1, b.lotesCotados.size());
    }

    // ---------------------------------------------------------------- compra

    @Test
    public void legadoCompraComOMesmoMapaDePrecosDevolvidoPeloMercado() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();

        assertSame(m.ultimaCotacaoDevolvida, m.precosRecebidosNaCompra);
    }

    @Test
    public void legadoMercadoQueAlteraOsPrecosNaCompraMudaOValorDoPedido() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        m.aoComprar = precos -> precos.put("LEI-0001", new BigDecimal("9.99"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        // RN-04 diz que os preços valem no instante da cotação; o legado usa o mapa alterado
        assertEquals(new BigDecimal("9.99"), r.getPedidos().get(0).getValoresPorSku().get("LEI-0001"));
    }

    @Test
    public void legadoNaoFazFailOverEAceitaCompraQueFalhouComProtocoloNulo() {
        MercadoFalso falha = mercado("Falha").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("caiu"));
        MercadoFalso reserva = mercado("Reserva").comPreco("LEI-0001", "2.00");
        SistemaCompras s = sistema(falha, reserva);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("Falha", r.getMercadoVencedor());
        assertNull(r.getProtocolo());
        assertEquals("null-ana", r.getPedidos().get(0).getId());
        assertEquals(0, reserva.chamadasComprar);
        assertEquals(1, repo.salvos.size());
    }

    @Test
    public void legadoAceitaProtocoloEmBranco() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00").comProtocolo("  ");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("  ", r.getProtocolo());
        assertEquals("  -ana", r.getPedidos().get(0).getId());
    }

    // ---------------------------------------------------------------- ordem das chamadas

    @Test
    public void legadoChamaOsMercadosEORepositorioNestaOrdem() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.receberLista("bia", lista("LEI-0001", 1));

        s.fecharRodada();

        assertEquals(List.of(
                "cotar:M",
                "comprar:M",      // a compra acontece ANTES de pedir o frete
                "nome:M",         // ResultadoRodada.mercadoVencedor
                "frete:M",
                "nome:M", "salvar:ana",
                "nome:M", "salvar:bia"), eventos);
    }

    @Test
    public void legadoChamaNomeDoMercadoQueFalhaNaCotacao() {
        MercadoFalso fora = mercado("Fora").falhandoAoCotar(new MercadoIndisponivelException("x"));
        MercadoFalso ok = mercado("Ok").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(fora, ok);
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();

        assertEquals(List.of("cotar:Fora", "nome:Fora", "cotar:Ok", "comprar:Ok", "nome:Ok",
                "frete:Ok", "nome:Ok", "salvar:ana"), eventos);
    }

    @Test
    public void legadoSalvaCadaPedidoAntesDeMontarOProximo() {
        repo.falhandoNoSalvar(1, new PersistenciaException("banco caiu", null));
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.receberLista("bia", lista("LEI-0001", 1));

        try {
            s.fecharRodada();
            fail("a falha do repositório deveria propagar");
        } catch (PersistenciaException esperado) {
            // o pedido de bia nem chegou a ser montado
        }
        assertEquals(List.of("cotar:M", "comprar:M", "nome:M", "frete:M", "nome:M", "salvar:ana"), eventos);
    }

    // ---------------------------------------------------------------- frete

    @Test(expected = IllegalArgumentException.class)
    public void falhaNoFreteFalhaAoFracionar() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00")
                .falhandoNoFrete(new MercadoIndisponivelException("sem frete"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();
    }

    @Test
    public void legadoFalhaNoFreteAconteceDepoisDaCompra() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00")
                .falhandoNoFrete(new MercadoIndisponivelException("sem frete"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        try {
            s.fecharRodada();
            fail("o fracionamento deveria falhar sem frete");
        } catch (IllegalArgumentException esperado) {
            // a compra já foi feita e nenhum pedido foi salvo
        }
        assertEquals(1, m.chamadasComprar);
        assertEquals(0, repo.salvos.size());
    }

    // ---------------------------------------------------------------- divisão e valores

    @Test
    public void calculaOsValoresComBigDecimalEDivideOFreteProporcional() {
        MercadoFalso m = mercado("Barato").comPreco("LEI-0001", "2.50").comPreco("ARZ-0002", "10.00")
                .comFrete("9.00").comProtocolo("P-42");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 2, "ARZ-0002", 1));
        s.receberLista("bia", lista("LEI-0001", 3));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("Barato", r.getMercadoVencedor());
        assertEquals("P-42", r.getProtocolo());
        assertEquals(new BigDecimal("31.50"), r.getTotalLote());

        Pedido ana = r.getPedidos().get(0);
        assertEquals("P-42-ana", ana.getId());
        assertEquals("ana", ana.getCompradorId());
        assertEquals("Barato", ana.getMercado());
        assertEquals("P-42", ana.getProtocolo());
        assertEquals(new BigDecimal("5.00"), ana.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), ana.getValoresPorSku().get("ARZ-0002"));
        assertEquals(new BigDecimal("15.00"), ana.getSubtotal());
        assertEquals(new BigDecimal("6.00"), ana.getFrete());
        assertEquals(new BigDecimal("21.00"), ana.getTotal());

        Pedido bia = r.getPedidos().get(1);
        assertEquals(new BigDecimal("7.50"), bia.getValoresPorSku().get("LEI-0001"));
        assertEquals(new BigDecimal("7.50"), bia.getSubtotal());
        assertEquals(new BigDecimal("3.00"), bia.getFrete());
        assertEquals(new BigDecimal("10.50"), bia.getTotal());
    }

    @Test
    public void naoPerdeCentavosNosArredondamentos() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "0.333").comFrete("10.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.receberLista("bia", lista("LEI-0001", 1));
        s.receberLista("caio", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        // RN-05: 0.333 x 3 = 0.999 -> 1.00; RN-07 reparte o frete proporcionalmente
        assertEquals(new BigDecimal("11.00"), r.getTotalLote());

        Pedido ana = r.getPedidos().get(0);
        assertEquals(new BigDecimal("0.34"), ana.getSubtotal());
        assertEquals(new BigDecimal("3.40"), ana.getFrete());
        assertEquals(new BigDecimal("3.74"), ana.getTotal());

        Pedido bia = r.getPedidos().get(1);
        assertEquals(new BigDecimal("0.33"), bia.getSubtotal());
        assertEquals(new BigDecimal("3.30"), bia.getFrete());
        assertEquals(new BigDecimal("3.63"), bia.getTotal());

        Pedido caio = r.getPedidos().get(2);
        assertEquals(new BigDecimal("0.33"), caio.getSubtotal());
        assertEquals(new BigDecimal("3.30"), caio.getFrete());
        assertEquals(new BigDecimal("3.63"), caio.getTotal());

        BigDecimal somaDosTotais = ana.getTotal().add(bia.getTotal()).add(caio.getTotal());
        assertEquals(new BigDecimal("11.00"), somaDosTotais);
    }

    @Test
    public void devolveOsPedidosEmOrdemDeComprador() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("zeca", lista("LEI-0001", 1));
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("ana", r.getPedidos().get(0).getCompradorId());
        assertEquals("zeca", r.getPedidos().get(1).getCompradorId());
        assertEquals("ana", repo.salvos.get(0).getCompradorId());
    }

    @Test
    public void legadoExpoeAsColecoesInternasSemProtecao() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        Map<String, Integer> itensDaAna = lista("LEI-0001", 1);
        s.receberLista("ana", itensDaAna);

        ResultadoRodada r = s.fecharRodada();

        Pedido ana = r.getPedidos().get(0);
        assertSame(itensDaAna, ana.getItens());
        ana.getValoresPorSku().put("XXX-9999", BigDecimal.ONE); // não lança
        r.getPedidos().clear();                                  // não lança
        assertEquals(0, r.getPedidos().size());
    }

    // ---------------------------------------------------------------- encerramento da rodada

    @Test
    public void legadoContadorEstaticoAumentaUmaVezPorRodada() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        int antes = SistemaCompras.contador;

        s.fecharRodada();

        // estado estático, compartilhado por todas as instâncias (e nunca lido)
        assertEquals(antes + 1, SistemaCompras.contador);
    }

    @Test
    public void legadoFecharSemListasCompraUmLoteVazio() {
        MercadoFalso m = mercado("M");
        SistemaCompras s = sistema(m);

        ResultadoRodada r = s.fecharRodada();

        assertEquals(1, m.chamadasComprar);
        assertEquals(0, m.loteComprado.size());
        assertEquals(0, r.getPedidos().size());
        assertEquals(new BigDecimal("0.00"), r.getTotalLote());
    }

    @Test
    public void legadoConsomeAsListasDepoisDeUmaRodadaBemSucedida() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.fecharRodada();

        ResultadoRodada segunda = s.fecharRodada();

        assertEquals(0, segunda.getPedidos().size());
        assertEquals(2, m.chamadasComprar);
    }

    @Test
    public void legadoCompraDeNovoSeOSalvamentoFalhou() {
        repo.falhandoNoSalvar(2, new PersistenciaException("banco caiu", null));
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));
        s.receberLista("bia", lista("LEI-0001", 1));
        try {
            s.fecharRodada();
            fail("a falha do repositório deveria propagar");
        } catch (PersistenciaException esperado) {
            // as listas não foram consumidas
        }

        ResultadoRodada segunda = s.fecharRodada();

        assertEquals(2, m.chamadasComprar);
        assertEquals(2, segunda.getPedidos().size());
        assertEquals(3, repo.salvos.size()); // ana duas vezes + bia
    }
}
