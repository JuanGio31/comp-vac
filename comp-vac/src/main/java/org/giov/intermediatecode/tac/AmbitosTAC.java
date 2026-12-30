package org.giov.intermediatecode.tac;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Gestiona los ámbitos léxicos y la resolución de nombres de variables TAC.
 */
final class AmbitosTAC {

    private final Deque<Map<String, String>> ambitos = new ArrayDeque<>();
    private int variable = 0;

    String declararVariable(String nombre, String prefijo) {
        if (ambitos.isEmpty()) ambitos.push(new HashMap<>());
        String operando = prefijo + "$" + nombre + "$" + (++variable);
        ambitos.peek().put(nombre, operando);
        return operando;
    }

    String resolverVariable(String nombre) {
        for (Map<String, String> ambito : ambitos) {
            String operando = ambito.get(nombre);
            if (operando != null) {
                return operando;
            }
        }
        return nombre;
    }

    /**
     * Abre un ámbito de nombres de variables TAC. Al cerrarlo se descarta su
     * contenido, permitiendo resolver correctamente variables sombreadas.
     */
    AutoCloseable abrirAmbito() {
        ambitos.push(new HashMap<>());
        return () -> {
            if (!ambitos.isEmpty()) {
                ambitos.pop();
            }
        };
    }
}
