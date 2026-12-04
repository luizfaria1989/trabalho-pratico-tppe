package supercompras;

public record Quantidade(int valor){
    public Quantidade {
        if (valor < 1 || valor > 999) {
            throw new EntradaInvalidaException("Quantidade inválida");
        }
    }
}