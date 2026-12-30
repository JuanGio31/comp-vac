package org.giov.backend.c;

import java.util.function.Function;
import java.util.function.Supplier;

final class EmisorControlFlujoC {

    private final Supplier<StringBuilder> cuerpo;
    private final Function<String, String> operand;

    EmisorControlFlujoC(Supplier<StringBuilder> cuerpo, Function<String, String> operand) {
        this.cuerpo = cuerpo;
        this.operand = operand;
    }

    void emitirEtiqueta(String etiqueta) {
        cuerpo.get().append("    ").append(etiqueta).append(":;\n");
    }

    void emitirSalto(String destino) {
        cuerpo.get().append("    goto ").append(destino).append(";\n");
    }

    void emitirRama(String operacion, String condicionExpresion, String destino) {
        String condicion = operand.apply(condicionExpresion);
        String expresion = "if (" + ("ifFalse".equals(operacion)
                ? "!(" + condicion + ")" : condicion) + ") goto " + destino + ";\n";
        cuerpo.get().append("    ").append(expresion);
    }
}