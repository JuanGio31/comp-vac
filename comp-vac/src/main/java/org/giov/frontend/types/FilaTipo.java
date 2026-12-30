package org.giov.frontend.types;

public record FilaTipo(
        String tipo,
        String categoria,
        Integer bytes,
        Integer alineacion,
        String origen,   // "Built-in" | "Usuario" | "Sistema"
        String detalle
) {
}