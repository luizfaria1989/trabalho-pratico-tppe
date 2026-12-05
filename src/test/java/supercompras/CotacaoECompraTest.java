package supercompras;

import static supercompras.CaracterizacaoReceberListaTest.lista;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** RN-05, RN-06 e RN-08: escolha do mercado e compra com fail-over. */
public class CotacaoECompraTest {

    private final List<String> eventos = new ArrayList<>();
    private final RepositorioEmMemoria repo = new RepositorioEmMemoria(eventos);

    private MercadoFalso mercado(String nome) {
        return new MercadoFalso(nome, eventos);
    }

    private SistemaCompras sistema(MercadoFalso... mercados) {
        return new SistemaCompras(List.of(mercados), repo);
    }

    @Test(expected = SemCotacaoValidaException.class)
    public void semNenhumaCotacaoValidaLancaSemCotacaoValida() {
        SistemaCompras s = sistema(mercado("Fora")
                .falhandoAoCotar(new MercadoIndisponivelException("caiu")));
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();
    }
    @Test(expected = CompraNaoRealizadaException.class)
    public void quandoOMercadoRecusaACompraLancaCompraNaoRealizada() {
        SistemaCompras s = sistema(mercado("Falha").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("caiu")));
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();
    }
    @Test
    public void quandoACompraFalhaTentaOProximoMercado() {
        MercadoFalso falha = mercado("Falha").comPreco("LEI-0001", "1.00")
                .falhandoAoComprar(new MercadoIndisponivelException("caiu"));
        MercadoFalso reserva = mercado("Reserva").comPreco("LEI-0001", "2.00").comProtocolo("P-9");
        SistemaCompras s = sistema(falha, reserva);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("Reserva", r.getMercadoVencedor());
        assertEquals("P-9", r.getProtocolo());
        assertEquals(1, falha.chamadasComprar);
        assertEquals(1, reserva.chamadasComprar);
    }
    @Test
    public void protocoloEmBrancoContaComoCompraRecusada() {
        MercadoFalso branco = mercado("Branco").comPreco("LEI-0001", "1.00").comProtocolo("  ");
        MercadoFalso reserva = mercado("Reserva").comPreco("LEI-0001", "2.00").comProtocolo("P-9");
        SistemaCompras s = sistema(branco, reserva);
        s.receberLista("ana", lista("LEI-0001", 1));

        ResultadoRodada r = s.fecharRodada();

        assertEquals("Reserva", r.getMercadoVencedor());
        assertEquals("P-9", r.getProtocolo());
    }
    @Test
    public void oFreteEntraNaEscolhaDoMercado() {
        MercadoFalso caro = mercado("Caro").comPreco("LEI-0001", "2.00").comFrete("100.00");
        MercadoFalso barato = mercado("Barato").comPreco("LEI-0001", "2.10").comFrete("0.00");
        SistemaCompras s = sistema(caro, barato);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Barato", s.fecharRodada().getMercadoVencedor());
    }
    @Test(expected = SemCotacaoValidaException.class)
    public void mercadoQueFalhaNoFreteEDesqualificado() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00")
                .falhandoNoFrete(new MercadoIndisponivelException("sem frete"));
        SistemaCompras s = sistema(m);
        s.receberLista("ana", lista("LEI-0001", 1));

        s.fecharRodada();
    }
    @Test
    public void totalArredondaCadaSkuAntesDeSomar() {
        MercadoFalso soma = mercado("Zebra").comPreco("LEI-0001", "0.13").comPreco("ARZ-0002", "0.12");
        MercadoFalso linha = mercado("Alfa").comPreco("LEI-0001", "0.125").comPreco("ARZ-0002", "0.125");
        SistemaCompras s = sistema(soma, linha);
        s.receberLista("ana", lista("LEI-0001", 1, "ARZ-0002", 1));

        assertEquals("Alfa", s.fecharRodada().getMercadoVencedor());
    }
    @Test
    public void emEmpateVenceOMercadoDeMenorNome() {
        MercadoFalso zeta = mercado("Zeta").comPreco("LEI-0001", "2.00");
        MercadoFalso alfa = mercado("Alfa").comPreco("LEI-0001", "2.00");
        SistemaCompras s = sistema(zeta, alfa);
        s.receberLista("ana", lista("LEI-0001", 1));

        assertEquals("Alfa", s.fecharRodada().getMercadoVencedor());
    }
    @Test
    public void fecharRodadaSemListaRecebidaFalhaRapido() {
        MercadoFalso m = mercado("M").comPreco("LEI-0001", "1.00");
        SistemaCompras s = sistema(m);

        try {
            s.fecharRodada();
            fail("fechar rodada sem lista deveria falhar antes de comprar");
        } catch (IllegalStateException esperado) {
            assertTrue(esperado.getMessage().contains("lista"));
        }
        assertEquals(0, m.chamadasComprar);
    }
    @Test
    public void construtorRejeitaListaDeMercadosVazia() {
        try {
            new SistemaCompras(List.of(), repo);
            fail("sem mercado nenhum não existe cotação possível");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("mercado"));
        }
    }

    @Test
    public void construtorRejeitaRepositorioNulo() {
        try {
            new SistemaCompras(List.of(mercado("M")), null);
            fail("sem repositório os pedidos não têm onde ser salvos");
        } catch (IllegalArgumentException esperado) {
            assertTrue(esperado.getMessage().contains("repositório"));
        }
    }
    @Test
    public void invarianteDaFilaDeCotacoesExigeOrdemCrescente() {
        assertTrue(SistemaCompras.emOrdemCrescenteDeTotal(
                List.of(new BigDecimal("1.00"), new BigDecimal("1.00"), new BigDecimal("2.00"))));
        assertFalse(SistemaCompras.emOrdemCrescenteDeTotal(
                List.of(new BigDecimal("2.00"), new BigDecimal("1.00"))));
    }
}