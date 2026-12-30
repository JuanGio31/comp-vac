package org.giov.intermediatecode.tac;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mantiene las dimensiones conocidas de cada operando que representa un
 * arreglo en TAC.
 */
final class DimensionesArregloTAC {

    private final Map<String, List<String>> dimensionesArreglos = new HashMap<>();

    void registrar(String operando, List<String> dimensiones) {
        if (operando == null || dimensiones == null || dimensiones.isEmpty()) return;
        dimensionesArreglos.put(operando, new ArrayList<>(dimensiones));
    }

    List<String> obtener(String operando) {
        List<String> dimensiones = dimensionesArreglos.get(operando);
        return dimensiones == null ? null : List.copyOf(dimensiones);
    }

    boolean tiene(String operando) {
        return operando != null && dimensionesArreglos.containsKey(operando);
    }

    void copiar(String origen, String destino) {
        List<String> dimensiones = dimensionesArreglos.get(origen);
        if (dimensiones != null && destino != null) {
            dimensionesArreglos.put(destino, new ArrayList<>(dimensiones));
        }
    }
}
