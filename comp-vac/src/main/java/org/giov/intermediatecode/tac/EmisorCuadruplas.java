package org.giov.intermediatecode.tac;

import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.List;

/**
 * Acumula las cuádruplas TAC y gestiona la numeración de temporales y
 * etiquetas.
 */
final class EmisorCuadruplas {

    static final String SALTO = "SALTO";

    private final List<Cuadrupla> cuadruplas = new ArrayList<>();
    private int temporal = 0;
    private int etiqueta = 0;

    List<Cuadrupla> listar() {
        return List.copyOf(cuadruplas);
    }

    String nuevoTemporal() {
        return "t" + (++temporal);
    }

    String nuevaEtiqueta() {
        return "L" + (++etiqueta);
    }

    void emitir(String op, String arg1, String arg2, String resultado) {
        cuadruplas.add(new Cuadrupla(op, arg1, arg2, resultado));
    }

    void emitirEtiqueta(String result) {
        emitir("label", null, null, result);
    }

    void emitirSalto(String result) {
        emitir("goto", null, null, result);
    }

    void emitirAsignacion(String nombre, String result) {
        emitir("=", nombre, null, result);
    }

    void emitirSiFalso(String condicion, String destino) {
        emitir("ifFalse", condicion, null, destino);
    }

    void emitirSiVerdadero(String condicion, String destino) {
        emitir("ifTrue", condicion, null, destino);
    }

    void emitirConcat(String arg1, String arg2, String resultado) {
        emitir("concat", arg1, arg2, resultado);
    }

    void emitirPrint(String valor) {
        emitir("print", valor, null, null);
    }

    void emitirSaltoLinea() {
        emitirPrint(SALTO);
    }

    String operacionBinaria(String operador, Tipo tipoResultado) {
        if ("+".equals(operador) && tipoResultado != null
                && "String".equals(tipoResultado.getNombre())) {
            return "concat";
        }
        return operador;
    }

    void emitirOperacionBinaria(String operador, String arg1, String arg2,
                                String resultado, Tipo tipoResultado) {
        String op = operacionBinaria(operador, tipoResultado);
        if ("concat".equals(op)) {
            emitirConcat(arg1, arg2, resultado);
        } else {
            emitir(op, arg1, arg2, resultado);
        }
    }

    String operacionScan(Tipo tipo) {
        String nombre = tipo == null ? "" : tipo.getNombre();
        return switch (nombre) {
            case "int" -> "SCAN_INT";
            case "double", "float" -> "SCAN_FLOAT";
            case "char" -> "SCAN_CHAR";
            default -> "SCAN_TEXT";
        };
    }

    void emitirScan(String destino, Tipo tipo) {
        emitir(operacionScan(tipo), null, null, destino);
    }

    void emitirArgumentos(List<String> argumentos) {
        for (int i = 0; i < argumentos.size(); i++) {
            emitir("arg", Integer.toString(i), argumentos.get(i), null);
        }
    }
}
