package supercompras;

public record Sku(String valor){
    public Sku {
        if (valor == null || !valor.matches("[A-Z]{3}-[0-9]{4}")) {
            throw new EntradaInvalidaException("SKU inválido");
        }
    }
}