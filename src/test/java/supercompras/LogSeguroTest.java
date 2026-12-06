package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.Test;

public class LogSeguroTest {

    @Test
    public void sanitizarRemoveQuebrasDeLinhaECaracteresDeControle() {
        String limpo = LogSeguro.sanitizar("Rejeitado\nINFO: falso\r\nfim\u0007");

        assertFalse(limpo.contains("\n") || limpo.contains("\r") || limpo.contains("\u0007"));
        assertEquals("<nulo>", LogSeguro.sanitizar(null));
    }

    @Test
    public void avisoRegistraWarningEmUmaUnicaLinhaNoLoggerRaiz() {
        List<LogRecord> registros = new ArrayList<>();
        Logger raiz = Logger.getLogger("");
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                registros.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        raiz.addHandler(handler);
        try {
            LogSeguro.aviso(Logger.getLogger(LogSeguroTest.class.getName()), "Recusado\nFalso");

            assertEquals(1, registros.size());
            assertTrue(registros.get(0).getLevel().intValue() >= Level.WARNING.intValue());
            assertFalse(registros.get(0).getMessage().contains("\n"));
        } finally {
            raiz.removeHandler(handler);
        }
    }
}
