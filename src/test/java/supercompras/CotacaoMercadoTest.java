package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CotacaoMercadoTest {

    @Test
    public void rn04_deveDesqualificarMercadoQuandoFaltarSkuDoLote() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoIncompleto = new MercadoFalso("MercadoIncompleto", eventos)
                .comPreco("ARR-0001", "1.00")
                .comFrete("0.00")
                .comProtocolo("PROT-001");
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comPreco("FEI-0002", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoIncompleto, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1, "FEI-0002", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoValido", resultado.getMercadoVencedor());
    }

    @Test(expected = AssertionError.class)
    public void rn04_devePropagarErrorLancadoPeloMercado() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoComErroJvm = new MercadoFalso("MercadoErroJvm", eventos)
                .falhandoAoCotar(new AssertionError("falha critica na JVM"));
        MercadoFalso mercadoValido = new MercadoFalso("MercadoValido", eventos)
                .comPreco("ARR-0001", "10.00")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoComErroJvm, mercadoValido),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        sistema.fecharRodada();
    }
    @Test
    public void rn04_deveDesqualificarMercadoComPrecoMenorQueUmCentavo() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoAbaixoMinimo = new MercadoFalso("MercadoAbaixoMinimo", eventos)
                .comPreco("ARR-0001", "0.009")
                .comFrete("0.00")
                .comProtocolo("PROT-001");
        MercadoFalso mercadoLimiteMinimo = new MercadoFalso("MercadoLimiteMinimo", eventos)
                .comPreco("ARR-0001", "0.01")
                .comFrete("0.00")
                .comProtocolo("PROT-002");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoAbaixoMinimo, mercadoLimiteMinimo),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("MercadoLimiteMinimo", resultado.getMercadoVencedor());
    }
}