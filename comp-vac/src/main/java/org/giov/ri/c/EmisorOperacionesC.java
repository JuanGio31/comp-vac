package org.giov.ri.c;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

final class EmisorOperacionesC {

    private final Function<String, String> operand;
    private final Function<String, String> tipoDe;
    private final Predicate<String> esCadena;
    private final BiConsumer<String, String> escribirDestino;
    private final EmisorCadenasC emisorCadenas;

    EmisorOperacionesC(Function<String, String> operand,
                       Function<String, String> tipoDe,
                       Predicate<String> esCadena,
                       BiConsumer<String, String> escribirDestino,
                       EmisorCadenasC emisorCadenas) {
        this.operand = operand;
        this.tipoDe = tipoDe;
        this.esCadena = esCadena;
        this.escribirDestino = escribirDestino;
        this.emisorCadenas = emisorCadenas;
    }

    void emitirOperacion(String op, String resultado, String a1, String a2) {
        if (("-".equals(op) || "+".equals(op)) && a2 == null) {
            String valor = operand.apply(a1);
            escribirDestino.accept(resultado, "-".equals(op) ? "-(" + valor + ")" : valor);
            return;
        }
        if (("==".equals(op) || "===".equals(op) || "!=".equals(op))
                && (esCadena.test(a1) || esCadena.test(a2))) {
            emisorCadenas.emitirIgualdadCadenas(op, a1, a2, resultado);
            return;
        }
        String izquierdo = operand.apply(a1);
        String derecho = operand.apply(a2);
        String expresion;
        if ("%".equals(op)) {
            expresion = "((int)(" + izquierdo + ") % (int)(" + derecho + "))";
        } else if ("/".equals(op) && esTipoEntero(tipoDe.apply(a1))
                && esTipoEntero(tipoDe.apply(a2))) {
            expresion = "((int)(" + izquierdo + ") / (int)(" + derecho + "))";
        } else {
            String operador = "===".equals(op) ? "==" : op;
            expresion = izquierdo + " " + operador + " " + derecho;
        }
        escribirDestino.accept(resultado, expresion);
    }

    void emitirConversion(String resultado, String valor, String tipo) {
        String expresion = operand.apply(valor);
        String normalizado = normalizarTipoToken(tipo);
        if ("int".equals(normalizado) || "char".equals(normalizado)
                || "bool".equals(normalizado)) {
            expresion = "(int)(" + expresion + ")";
        } else if ("double".equals(normalizado)) {
            expresion = "(double)(" + expresion + ")";
        }
        escribirDestino.accept(resultado, expresion);
    }

    private boolean esTipoEntero(String tipo) {
        return "int".equals(tipo) || "char".equals(tipo) || "bool".equals(tipo);
    }

    private String normalizarTipoToken(String token) {
        if (token == null) return null;
        return switch (token) {
            case "int", "char", "bool", "String", "double" -> token;
            case "float" -> "double";
            default -> token;
        };
    }
}