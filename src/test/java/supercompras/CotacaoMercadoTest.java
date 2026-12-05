package supercompras;

import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class CotacaoMercadoTest {

    @Test
    public void rn04_deveDesqualificarMercadoQuandoFaltarSkuDoLote() {
        List<String> eventos = new ArrayList<>();
        MercadoFalso mercadoIncompleto = new MercadoFalso("MercadoIncompleto", eventos)
                .comPreco("ARR-0001", "5.00")
                .comFrete("0.00")
                .comProtocolo("PROT-001");

        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoIncompleto),
                new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("ARR-0001", 1, "FEI-0002", 1));

        assertThrows(SemCotacaoValidaException.class, sistema::fecharRodada);
    }
}