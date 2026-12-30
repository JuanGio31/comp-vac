package org.giov.backend.c;

import org.giov.backend.memoria.GeneradorStack;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

final class EmisorAccesosC {

    private static final Pattern TEMPORAL = Pattern.compile("^t\\d+$");

    private final Supplier<StringBuilder> cuerpo;
    private final GeneradorStack stack;
    private final Supplier<String> funcionActual;
    private final Supplier<String> nuevoDirTemp;
    private final Function<String, String> materializarCadena;
    private final Function<String, String> tipoDe;
    private final BiFunction<String, String, Integer> offsetCampo;

    EmisorAccesosC(Supplier<StringBuilder> cuerpo,
                   GeneradorStack stack,
                   Supplier<String> funcionActual,
                   Supplier<String> nuevoDirTemp,
                   Function<String, String> materializarCadena,
                   Function<String, String> tipoDe,
                   BiFunction<String, String, Integer> offsetCampo) {
        this.cuerpo = cuerpo;
        this.stack = stack;
        this.funcionActual = funcionActual;
        this.nuevoDirTemp = nuevoDirTemp;
        this.materializarCadena = materializarCadena;
        this.tipoDe = tipoDe;
        this.offsetCampo = offsetCampo;
    }

    String operand(String s) {
        if (s == null || "null".equals(s)) return "0";
        if (LiteralesC.esCadenaLiteral(s)) return materializarCadena.apply(s);
        if (LiteralesC.esCaracterLiteral(s)) return LiteralesC.aCodigoC(s);
        if (LiteralesC.esLiteral(s)) return LiteralesC.aCodigoC(s);
        if (TEMPORAL.matcher(s).matches()) {
            String temporalPila = accesoTemporalEnPila(s);
            return temporalPila != null ? temporalPila : s;
        }
        if (s.startsWith("*")) return "heap[(int)(" + operand(s.substring(1)) + ")]";
        if (esAccesoArreglo(s)) {
            String base = operand(baseAcceso(s));
            String indice = operand(indiceAcceso(s));
            String direccion = nuevoDirTemp.get();
            cuerpo.get().append("    ").append(direccion).append(" = ").append(base)
                    .append(" + ").append(indice).append(";\n");
            return "heap[(int)" + direccion + "]";
        }
        return "stack[(int)" + addr(s) + "]";
    }

    void escribirDestino(String destino, String valorExpresion) {
        if (destino == null) return;
        StringBuilder salida = cuerpo.get();
        if (TEMPORAL.matcher(destino).matches()) {
            Integer offset = stack.offsetTemporal(funcionActual.get(), destino);
            if (offset != null) {
                salida.append("    stack[(int)(P + ").append(offset).append(")] = ")
                        .append(valorExpresion).append(";\n");
            } else {
                salida.append("    ").append(destino).append(" = ").append(valorExpresion).append(";\n");
            }
            return;
        }
        if (destino.startsWith("*")) {
            String direccion = operand(destino.substring(1));
            salida.append("    heap[(int)").append(direccion).append("] = ")
                    .append(valorExpresion).append(";\n");
            return;
        }
        if (esAccesoArreglo(destino)) {
            String base = operand(baseAcceso(destino));
            String indice = operand(indiceAcceso(destino));
            String direccion = nuevoDirTemp.get();
            salida.append("    ").append(direccion).append(" = ").append(base)
                    .append(" + ").append(indice).append(";\n");
            salida.append("    heap[(int)").append(direccion).append("] = ")
                    .append(valorExpresion).append(";\n");
            return;
        }
        String direccion = addr(destino);
        salida.append("    stack[(int)").append(direccion).append("] = ")
                .append(valorExpresion).append(";\n");
    }

    void emitirDireccionIndice(String resultado, String baseExpresion, String indiceExpresion) {
        String base = operand(baseExpresion);
        String indice = operand(indiceExpresion);
        escribirDestino(resultado, base + " + " + indice);
    }

    void emitirCargaIndice(String resultado, String baseExpresion, String indiceExpresion) {
        String base = operand(baseExpresion);
        String indice = operand(indiceExpresion);
        escribirDestino(resultado, "heap[(int)(" + base + " + " + indice + ")]");
    }

    void emitirFieldAddr(String resultado, String baseExpresion, String campo) {
        String tipo = tipoDe.apply(baseExpresion);
        int offset = offsetCampo.apply(tipo, campo);
        String base = operand(baseExpresion);
        escribirDestino(resultado, base + " + " + offset);
    }

    void emitirGetField(String resultado, String baseExpresion, String campo) {
        String tipo = tipoDe.apply(baseExpresion);
        int offset = offsetCampo.apply(tipo, campo);
        String base = operand(baseExpresion);
        String direccion = nuevoDirTemp.get();
        cuerpo.get().append("    ").append(direccion).append(" = ").append(base)
                .append(" + ").append(offset).append(";\n");
        escribirDestino(resultado, "heap[(int)" + direccion + "]");
    }

    void emitirStore(String direccionExpresion, String valorExpresion) {
        String valor = operand(valorExpresion);
        String direccion = operand(direccionExpresion);
        cuerpo.get().append("    heap[(int)").append(direccion).append("] = ").append(valor).append(";\n");
    }


    private String accesoTemporalEnPila(String temporal) {
        Integer offset = stack.offsetTemporal(funcionActual.get(), temporal);
        return offset == null ? null : "stack[(int)(P + " + offset + ")]";
    }

    private String addr(String var) {
        String direccion = nuevoDirTemp.get();
        String base = var.startsWith("global$") ? "0" : "P";
        cuerpo.get().append("    ").append(direccion).append(" = ").append(base).append(" + ")
                .append(stack.offsetDe(var)).append(";\n");
        return direccion;
    }

    private boolean esAccesoArreglo(String s) {
        return s != null && s.indexOf('[') > 0 && s.endsWith("]");
    }

    private String baseAcceso(String s) {
        return s.substring(0, s.indexOf('['));
    }

    private String indiceAcceso(String s) {
        return s.substring(s.indexOf('[') + 1, s.length() - 1);
    }
}