package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * TESTES DE CARACTERIZAÇÃO de {@link SistemaCompras#receberLista}.
 *
 * <p>Eles registram o que o legado faz HOJE, inclusive o que está errado em relação às
 * regras de negócio (RN-01 e RN-02). Servem de rede de segurança para refatorar sem mudar
 * comportamento. Quando uma dupla corrigir uma regra com TDD, o teste correspondente aqui
 * deve ser alterado num commit {@code test:} ou {@code fix:}, nunca num {@code refactor:}.
 */
public class CaracterizacaoReceberListaTest {

    private final List<String> eventos = new ArrayList<>();
    private final MercadoFalso mercado = new MercadoFalso("M", eventos)
            .comPreco("LEI-0001", "1.00")
            .comPreco("ARZ-0002", "1.00");
    private final RepositorioEmMemoria repo = new RepositorioEmMemoria(eventos);
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);

    static Map<String, Integer> lista(Object... skuQuantidade) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < skuQuantidade.length; i += 2) {
            m.put((String) skuQuantidade[i], (Integer) skuQuantidade[i + 1]);
        }
        return m;
    }

    @Test
    public void legadoIgnoraListaNulaSemErro() {
        sistema.receberLista("ana", null);

        try {
            sistema.fecharRodada();
            fail("a lista nula foi ignorada, logo nao ha nada pendente");
        } catch (IllegalStateException esperado) {
            // a lista nula não foi registrada: a rodada não tem o que fechar
        }
    }

    @Test
    public void legadoAceitaIdentificadorESkuInvalidos() {
        sistema.receberLista("Ana Maria\n", lista("leite", 0));
        mercado.comPreco("leite", "1.00");

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals(1, r.getPedidos().size());
        assertEquals("Ana Maria\n", r.getPedidos().get(0).getCompradorId());
    }

    @Test
    public void legadoSegundaListaDoMesmoCompradorSubstituiAPrimeira() {
        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("ana", lista("ARZ-0002", 5));

        ResultadoRodada r = sistema.fecharRodada();

        assertEquals(1, r.getPedidos().size());
        assertEquals(lista("ARZ-0002", 5), r.getPedidos().get(0).getItens());
    }

    @Test
    public void legadoGuardaOMapaDoChamadorSemCopia() {
        Map<String, Integer> itens = lista("LEI-0001", 2);
        sistema.receberLista("ana", itens);

        itens.put("LEI-0001", 7);
        ResultadoRodada r = sistema.fecharRodada();

        assertEquals(Integer.valueOf(7), mercado.lotesCotados.get(0).get("LEI-0001"));
        assertEquals(new BigDecimal("7.00"), r.getPedidos().get(0).getSubtotal());
    }

    @Test
    public void legadoImprimeAEntradaBrutaNoSystemOut() {
        PrintStream original = System.out;
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        System.setOut(new PrintStream(saida, true));
        try {
            sistema.receberLista("ana", lista("LEI-0001", 2));
        } finally {
            System.setOut(original);
        }

        assertTrue(saida.toString().contains("Recebendo lista de ana com itens {LEI-0001=2}"));
    }
}
