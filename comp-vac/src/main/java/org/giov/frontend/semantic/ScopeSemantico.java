package org.giov.frontend.semantic;

import org.giov.frontend.symbols.tabla.TablaSimbolos;

/**
 * Representa un scope abierto en la tabla de símbolos. Al cerrarse, sale del
 * scope automáticamente, incluso si ocurre una excepción durante el análisis.
 */
public final class ScopeSemantico implements AutoCloseable {
    private final TablaSimbolos tabla;
    private boolean cerrado;

    private ScopeSemantico(TablaSimbolos tabla) {
        this.tabla = tabla;
    }

    static ScopeSemantico abrir(TablaSimbolos tabla, String nombre) {
        tabla.entrarScope(nombre);
        return new ScopeSemantico(tabla);
    }

    @Override
    public void close() {
        if (cerrado) return;
        cerrado = true;
        tabla.salirScope();
    }
}
