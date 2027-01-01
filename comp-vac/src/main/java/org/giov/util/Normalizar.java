package org.giov.util;

import java.util.Locale;

public final class Normalizar {

    private Normalizar() {
    }

    /**
     * Convierte los alias de tipos de los lenguajes a sus nombres canónicos.
     */
    public static String tipo(String raw) {
        if (raw == null) return null;
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "entero", "numerus", "int", "integer" -> "int";
            case "flotante", "decimalis", "double", "float" -> "double";
            case "cadena", "textum", "string" -> "String";
            case "caracter", "littera", "char" -> "char";
            case "bool", "boolean" -> "bool";
            case "void" -> "void";
            case "null", "nulo" -> "null";
            default -> raw;
        };
    }
}
