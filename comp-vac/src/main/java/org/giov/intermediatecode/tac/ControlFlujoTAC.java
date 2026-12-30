package org.giov.intermediatecode.tac;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Mantiene las pilas de etiquetas de salida y continuar para las sentencias
 * de control de flujo.
 */
final class ControlFlujoTAC {

    private final Deque<String> etiquetasSalida = new ArrayDeque<>();
    private final Deque<String> etiquetasContinuar = new ArrayDeque<>();

    void apilarSalida(String etiqueta) {
        etiquetasSalida.push(etiqueta);
    }

    void desapilarSalida() {
        etiquetasSalida.pop();
    }

    void apilarContinuar(String etiqueta) {
        etiquetasContinuar.push(etiqueta);
    }

    void desapilarContinuar() {
        etiquetasContinuar.pop();
    }

    String etiquetaSalidaActual() {
        return etiquetasSalida.isEmpty() ? null : etiquetasSalida.peek();
    }

    String etiquetaContinuarActual() {
        return etiquetasContinuar.isEmpty() ? null : etiquetasContinuar.peek();
    }
}
