package org.giov.frontend.symbols.modelo;

public enum ModificadorAcceso {
    PUBLIC,
    PRIVATE,
    PROTECTED,
    DEFAULT;

    public static ModificadorAcceso desdeTexto(String modificador) {
        if (modificador == null) return DEFAULT;
        return switch (modificador) {
            case "public" -> PUBLIC;
            case "private" -> PRIVATE;
            case "protected" -> PROTECTED;
            default -> throw new IllegalArgumentException("Modificador de acceso desconocido: " + modificador);
        };
    }
}