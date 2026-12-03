package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class IdentificadorCompradorTest {
    @Test
    public void compradorAceitaIdentificadorValido() {
        Comprador comprador = new Comprador("ana");

        assertEquals("ana", comprador.id());
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorComInicialMaiúscula() {
        new Comprador("Ana");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorComMenosDeTresCaracteres() {
        new Comprador("fu");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorComMaisDeTrintaCaracteres() {
        String identificador = "a".repeat(31);
        new Comprador(identificador);
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorComEspaços() {
        new Comprador("ana maria");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorComMaiúsculasNoMeio() {
        new Comprador("anaMaria");
    }

    @Test(expected = EntradaInvalidaException.class)
    public void compradorRejeitaIdentificadorNulo() {
        new Comprador(null);
    }
}