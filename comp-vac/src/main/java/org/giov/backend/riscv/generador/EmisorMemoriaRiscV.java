package org.giov.backend.riscv.generador;

import org.giov.backend.memoria.GeneradorStack;

import java.util.Map;

/**
 * Emite instrucciones RISC-V para carga/almacenamiento de operandos, stack, heap y punteros.
 */
final class EmisorMemoriaRiscV {

    private final GeneradorStack stack;
    private final Map<String, String> temporalesMain;
    private EmisorCadenasRiscV emisorCadenas;
    private StringBuilder cuerpo;
    private String funcionActual;

    EmisorMemoriaRiscV(GeneradorStack stack, Map<String, String> temporalesMain) {
        this.stack = stack;
        this.temporalesMain = temporalesMain;
    }

    /** Asocia el emisor usado para materializar literales de cadena. */
    void setEmisorCadenas(EmisorCadenasRiscV emisorCadenas) {
        this.emisorCadenas = emisorCadenas;
    }

    /** Indica el buffer y la función donde se emitirán las instrucciones. */
    void setContextoEmision(StringBuilder cuerpo, String funcionActual) {
        this.cuerpo = cuerpo;
        this.funcionActual = funcionActual;
    }

    /** Carga un operando en un registro flotante, resolviendo literales y memoria. */
    void cargarOperando(String operando, String registroFloat) {
        if (operando == null || "null".equals(operando)) {
            cuerpo.append("    fmv.w.x ").append(registroFloat).append(", zero\n");
            return;
        }
        if (AnalizadorTiposRiscV.esLiteralCadena(operando)) {
            emisorCadenas.materializarCadena(operando, registroFloat);
            return;
        }
        if (AnalizadorTiposRiscV.esLiteralCaracter(operando)) {
            emitirFloatEntero(registroFloat, EmisorCadenasRiscV.codigoCaracter(operando));
            return;
        }
        if ("true".equals(operando) || "false".equals(operando)) {
            emitirFloatEntero(registroFloat, "true".equals(operando) ? 1 : 0);
            return;
        }
        if (operando.matches("[-+]?\\d+")) {
            try {
                emitirFloatEntero(registroFloat, Integer.parseInt(operando));
            } catch (NumberFormatException e) {
                cuerpo.append("    li t0, ").append(operando).append('\n')
                        .append("    fcvt.s.w ").append(registroFloat).append(", t0\n");
            }
            return;
        }
        if (operando.matches("[-+]?(?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?")
                && operando.matches(".*[.eE].*")) {
            int bits = Float.floatToIntBits(Float.parseFloat(operando));
            cuerpo.append("    li t0, ").append(bits).append('\n')
                    .append("    fmv.w.x ").append(registroFloat).append(", t0\n");
            return;
        }
        if (operando.startsWith("*")) {
            cargarOperando(operando.substring(1), "ft5");
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n");
            cargarCeldaHeap("t0", registroFloat);
            return;
        }
        if (esAccesoArreglo(operando)) {
            int abre = operando.indexOf('[');
            String base = operando.substring(0, abre);
            String indice = operando.substring(abre + 1, operando.length() - 1);
            cargarOperando(base, "ft5");
            cargarOperando(indice, "ft6");
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n    fcvt.w.s t1, ft6, rtz\n    add t0, t0, t1\n");
            cargarCeldaHeap("t0", registroFloat);
            return;
        }
        cargarVariable(operando, registroFloat);
    }

    /** Guarda un registro flotante en el destino TAC indicado. */
    void guardarDestino(String destino, String registroFloat) {
        if (destino == null) return;
        if (destino.startsWith("*")) {
            cargarOperando(destino.substring(1), "ft5");
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n");
            guardarCeldaHeap("t0", registroFloat);
            return;
        }
        if (esAccesoArreglo(destino)) {
            int abre = destino.indexOf('[');
            cargarOperando(destino.substring(0, abre), "ft5");
            cargarOperando(destino.substring(abre + 1, destino.length() - 1), "ft6");
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n    fcvt.w.s t1, ft6, rtz\n    add t0, t0, t1\n");
            guardarCeldaHeap("t0", registroFloat);
            return;
        }
        String temporalMain = temporalesMain.get(destino);
        if (temporalMain != null && AnalizadorTiposRiscV.esFuncionPrincipal(funcionActual)) {
            cuerpo.append("    la t0, ").append(temporalMain).append('\n')
                    .append("    fsw ").append(registroFloat).append(", 0(t0)\n");
            return;
        }
        Integer offsetTemporal = AnalizadorTiposRiscV.TEMPORAL.matcher(destino).matches()
                ? stack.offsetTemporal(funcionActual, destino) : null;
        if (offsetTemporal != null) {
            emitirStoreStackOffset(offsetTemporal, registroFloat);
        } else if (destino.startsWith("global$")) {
            Integer offset = stack.getOffsets().get(destino);
            emitirStoreStackAbsoluto(offset == null ? stack.offsetDe(destino) : offset, registroFloat);
        } else {
            emitirStoreStackOffset(stack.offsetDe(destino), registroFloat);
        }
    }

    /** Carga en un registro el valor de una celda del stack. */
    void emitirCargaStackOffset(int offset, String destino) {
        cuerpo.append("    li t0, ").append(offset).append("\n    add t0, t0, s0\n")
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    flw ").append(destino).append(", 0(t0)\n");
    }

    /** Guarda un registro en una celda del stack. */
    void emitirStoreStackOffset(int offset, String fuente) {
        if ("zero".equals(fuente)) {
            cuerpo.append("    fmv.w.x ft6, zero\n");
            fuente = "ft6";
        }
        cuerpo.append("    li t0, ").append(offset).append("\n    add t0, t0, s0\n")
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    fsw ").append(fuente).append(", 0(t0)\n");
    }

    /** Carga una celda del heap a partir de su índice. */
    void cargarCeldaHeap(String indice, String destino) {
        cuerpo.append("    slli t4, ").append(indice).append(", 2\n")
                .append("    la t5, heap\n    add t5, t5, t4\n")
                .append("    flw ").append(destino).append(", 0(t5)\n");
    }

    /** Guarda un registro en una celda del heap a partir de su índice. */
    void guardarCeldaHeap(String indice, String fuente) {
        if ("zero".equals(fuente)) {
            cuerpo.append("    fmv.w.x ft6, zero\n");
            fuente = "ft6";
        }
        cuerpo.append("    slli t4, ").append(indice).append(", 2\n")
                .append("    la t5, heap\n    add t5, t5, t4\n")
                .append("    fsw ").append(fuente).append(", 0(t5)\n");
    }

    /** Suma base e índice y deja en t2 la celda del heap resultante. */
    void calcularIndiceHeap(String base, String indice) {
        cargarOperando(base, "ft5");
        cargarOperando(indice, "ft6");
        cuerpo.append("    fcvt.w.s t0, ft5, rtz\n    fcvt.w.s t1, ft6, rtz\n    add t2, t0, t1\n");
    }

    /** Suma la cantidad indicada al puntero de pila sp. */
    void ajustarSp(int cantidad) {
        if (cantidad == 0) return;
        if (cantidad >= -2048 && cantidad <= 2047) {
            cuerpo.append("    addi sp, sp, ").append(cantidad).append('\n');
        } else {
            cuerpo.append("    li t6, ").append(Math.abs(cantidad)).append('\n')
                    .append(cantidad < 0 ? "    sub sp, sp, t6\n" : "    add sp, sp, t6\n");
        }
    }

    /** Suma la cantidad indicada al puntero de pila de datos s0. */
    void ajustarP(int cantidad) {
        if (cantidad >= -2048 && cantidad <= 2047) {
            cuerpo.append("    addi s0, s0, ").append(cantidad).append('\n');
        } else {
            cuerpo.append("    li t6, ").append(Math.abs(cantidad)).append('\n')
                    .append(cantidad < 0 ? "    sub s0, s0, t6\n" : "    add s0, s0, t6\n");
        }
    }

    /** Convierte un entero a flotante y lo carga en el registro indicado. */
    private void emitirFloatEntero(String registroFloat, int valor) {
        cuerpo.append("    li t0, ").append(valor).append('\n')
                .append("    fcvt.s.w ").append(registroFloat).append(", t0\n");
    }

    /** Carga una variable desde el stack o desde los temporales de main. */
    private void cargarVariable(String variable, String registroFloat) {
        String temporalMain = temporalesMain.get(variable);
        if (temporalMain != null && AnalizadorTiposRiscV.esFuncionPrincipal(funcionActual)) {
            cuerpo.append("    la t0, ").append(temporalMain).append('\n')
                    .append("    flw ").append(registroFloat).append(", 0(t0)\n");
            return;
        }
        Integer offsetTemporal = AnalizadorTiposRiscV.TEMPORAL.matcher(variable).matches()
                ? stack.offsetTemporal(funcionActual, variable) : null;
        if (offsetTemporal != null) {
            emitirCargaStackOffset(offsetTemporal, registroFloat);
            return;
        }
        Integer offsetGlobal = stack.getOffsets().get(variable);
        if (variable.startsWith("global$")) {
            emitirCargaStackAbsoluto(offsetGlobal == null ? stack.offsetDe(variable) : offsetGlobal,
                    registroFloat);
        } else {
            emitirCargaStackOffset(stack.offsetDe(variable), registroFloat);
        }
    }

    /** Carga una dirección absoluta del stack global. */
    private void emitirCargaStackAbsoluto(int offset, String destino) {
        cuerpo.append("    li t0, ").append(offset).append('\n')
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    flw ").append(destino).append(", 0(t0)\n");
    }

    /** Guarda un valor en una dirección absoluta del stack global. */
    private void emitirStoreStackAbsoluto(int offset, String fuente) {
        cuerpo.append("    li t0, ").append(offset).append('\n')
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    fsw ").append(fuente).append(", 0(t0)\n");
    }

    /** Indica si el operando tiene la forma base[índice]. */
    private static boolean esAccesoArreglo(String operando) {
        return operando != null && operando.indexOf('[') > 0 && operando.endsWith("]");
    }
}
