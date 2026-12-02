package supercompras;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class IdentificadorCompradorTest {
    @Test
    public void compradorAceitaIdentificadorValido() {
        Comprador comprador = new Comprador("ana");

        assertEquals("ana", comprador.id());
    }
}