package org.giov.backend.c;

import org.giov.backend.memoria.GeneradorStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class EmisorDeclaracionesC {

    private final GeneradorStack stack;
    private final GeneradorHeap heap;

    EmisorDeclaracionesC(GeneradorStack stack, GeneradorHeap heap) {
        this.stack = stack;
        this.heap = heap;
    }

    void emitirHeaders(StringBuilder sb) {
        sb.append("/* ===================================================== */\n");
        sb.append("/* C generado por GeneradorC (maquina de pila)         */\n");
        sb.append("/* ===================================================== */\n\n");
        sb.append("#include <stdio.h>\n");
        sb.append("\n");
    }

    void emitirDeclaraciones(StringBuilder sb, Collection<String> temporales,
                             Collection<String> dirTemps, boolean usaScanInt,
                             boolean usaScanFloat, boolean usaScanChar,
                             boolean usaScanTexto, boolean usaBufferNumero) {
        sb.append("float stack[100000];\n");
        sb.append("float heap[100000];\n");
        sb.append("float P;\n");
        sb.append("float H;\n");

        List<String> all = new ArrayList<>(temporales);
        all.addAll(dirTemps);
        if (!all.isEmpty()) {
            sb.append("float ").append(String.join(", ", all)).append(";\n");
        }
        if (usaScanInt) sb.append("int scan_int_tmp;\n");
        if (usaScanFloat) sb.append("float scan_float_tmp;\n");
        if (usaScanChar) sb.append("char scan_char_tmp;\n");
        if (usaScanTexto) sb.append("char scan_text_tmp[4096];\n");
        if (usaBufferNumero) sb.append("char buffer_numero_tmp[64];\n");
        sb.append("\n");

        sb.append(stack.emitirPlan());
        sb.append(heap.emitirPlan());
        sb.append("\n");
    }
}