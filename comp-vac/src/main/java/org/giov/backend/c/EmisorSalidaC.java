package org.giov.backend.c;

import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class EmisorSalidaC {

    private final Supplier<StringBuilder> cuerpo;
    private final Function<String, String> operand;
    private final Function<String, String> tipoDe;
    private final Predicate<String> esCadena;
    private final EmisorCadenasC emisorCadenas;

    EmisorSalidaC(Supplier<StringBuilder> cuerpo,
                  Function<String, String> operand,
                  Function<String, String> tipoDe,
                  Predicate<String> esCadena,
                  EmisorCadenasC emisorCadenas) {
        this.cuerpo = cuerpo;
        this.operand = operand;
        this.tipoDe = tipoDe;
        this.esCadena = esCadena;
        this.emisorCadenas = emisorCadenas;
    }

    void emitirPrint(String valor) {
        StringBuilder salida = cuerpo.get();
        if (valor == null || "SALTO".equals(valor)) {
            emitirSaltoLinea();
            return;
        }
        if (LiteralesC.esCadenaLiteral(valor)) {
            emisorCadenas.emitirPrintCadena(emisorCadenas.materializarCadena(valor));
            return;
        }
        if (LiteralesC.esCaracterLiteral(valor)) {
            salida.append("    printf(\"%c\", (int)")
                    .append(LiteralesC.aCodigoC(valor)).append(");\n");
            return;
        }
        if (esCadena.test(valor)) {
            emisorCadenas.emitirPrintCadena(operand.apply(valor));
            return;
        }
        String expresion = operand.apply(valor);
        String tipo = tipoDe.apply(valor);
        if ("bool".equals(tipo)) {
            salida.append("    printf(\"%s\", ((int)").append(expresion)
                    .append(") ? \"verum\" : \"falsus\");\n");
            return;
        }
        if ("char".equals(tipo)) {
            salida.append("    printf(\"%c\", (int)").append(expresion).append(");\n");
            return;
        }
        if ("double".equals(tipo)) {
            salida.append("    printf(\"%g\", (float)").append(expresion).append(");\n");
            return;
        }
        salida.append("    printf(\"%d\", (int)").append(expresion).append(");\n");
    }

    void emitirSaltoLinea() {
        cuerpo.get().append("    printf(\"%c\", 10);\n");
    }
}