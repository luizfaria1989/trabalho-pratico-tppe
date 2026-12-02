package supercompras;

public record Comprador(String id) {
    public Comprador {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_.-]{2,29}")) {
            throw new EntradaInvalidaException("Identificador inválido");
        }
    }
}