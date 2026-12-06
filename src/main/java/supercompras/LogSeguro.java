package supercompras;

import java.util.Objects;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/** Utilitário compartilhado de escrita segura em log (RN-02 e RN-11). */
public final class LogSeguro {

    private static final Pattern CONTROLE_LOG = Pattern.compile("[\\r\\n\\p{Cntrl}]");

    private LogSeguro() {
    }

    public static String sanitizar(String valor) {
        if (valor == null) {
            return "<nulo>";
        }
        return CONTROLE_LOG.matcher(valor).replaceAll(" ");
    }

    public static void aviso(Logger logger, String mensagem) {
        Objects.requireNonNull(logger, "logger nao pode ser nulo");
        logger.warning(sanitizar(mensagem));
    }
}
