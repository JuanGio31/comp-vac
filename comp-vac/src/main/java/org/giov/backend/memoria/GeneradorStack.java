package org.giov.backend.memoria;

import org.giov.intermediatecode.tac.Cuadrupla;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

public class GeneradorStack {

    private static final Pattern TEMPORAL = Pattern.compile("^t\\d+$");
    private static final Pattern ETIQUETA = Pattern.compile("^L\\d+$");

    private final Map<String, Integer> offsets = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> temporalesPorFuncion = new LinkedHashMap<>();
    private final Map<String, Integer> tamanioMarcos = new LinkedHashMap<>();
    private final Map<String, Map<Integer, Integer>> parametrosPorFuncion = new LinkedHashMap<>();
    private int cantidadGlobales;

    public GeneradorStack(List<Cuadrupla> cuadruplas) {
        analizar(cuadruplas);
    }

    private void analizar(List<Cuadrupla> cuadruplas) {
        analizarGlobales(cuadruplas);
        analizarMarcos(cuadruplas);
    }

    private void analizarGlobales(List<Cuadrupla> cuadruplas) {
        for (Cuadrupla c : cuadruplas) {
            asignarGlobal(c.resultado());
            asignarGlobal(c.arg1());
            asignarGlobal(c.arg2());
        }
    }

    private void analizarMarcos(List<Cuadrupla> cuadruplas) {
        Map<String, Integer> siguientes = new LinkedHashMap<>();
        siguientes.put("_M", cantidadGlobales);
        String fn = null;
        for (Cuadrupla c : cuadruplas) {
            if ("func_begin".equals(c.op())) {
                fn = c.arg1();
                siguientes.putIfAbsent(scope(fn), inicioMarco(fn));
                continue;
            }
            if ("func_end".equals(c.op())) {
                fn = null;
                continue;
            }
            if ("param_decl".equals(c.op())) {
                asignarParametro(c.arg2(), fn, parseInt(c.arg1()), siguientes);
                continue;
            }

            asignarOperandos(c, fn, siguientes);
        }
        tamanioMarcos.putAll(siguientes);
    }

    private void asignarOperandos(Cuadrupla cuadrupla, String fn,
                                 Map<String, Integer> siguientes) {
        switch (cuadrupla.op()) {
            case "=", "+", "-", "*", "/", "%", "==", "===", "!=", "<", ">",
                    "<=", ">=", "&&", "||", "concat", "index_addr", "load_index" ->
                    asignarOperandos(fn, siguientes, cuadrupla.resultado(),
                            cuadrupla.arg1(), cuadrupla.arg2());
            case "check_index" ->
                    asignarOperandos(fn, siguientes, cuadrupla.arg1(), cuadrupla.arg2());
            case "!", "ifTrue", "ifFalse", "print", "return", "convert",
                    "SCAN_INT", "SCAN_FLOAT", "SCAN_CHAR", "SCAN_TEXT",
                    "new_array_init", "field_addr", "get_field", "store" ->
                    asignarOperandos(fn, siguientes, cuadrupla.resultado(), cuadrupla.arg1());
            case "new" -> asignarOperandos(fn, siguientes,
                    cuadrupla.resultado(), cuadrupla.arg2());
            case "new_array", "read", "call" ->
                    asignarOperandos(fn, siguientes, cuadrupla.resultado());
            case "arg" -> asignarOperandos(fn, siguientes, cuadrupla.arg2());
            default -> { }
        }
    }

    private void asignarOperandos(String fn, Map<String, Integer> siguientes, String... operandos) {
        for (String operando : operandos) {
            asignar(operando, fn, siguientes);
        }
    }

    private void asignarGlobal(String s) {
        if (s == null) return;
        for (String operando : separarOperandos(s)) {
            if (operando.startsWith("global$") && !offsets.containsKey(operando)) {
                offsets.put(operando, cantidadGlobales++);
            }
        }
    }

    /**
     * Separa un operando de arreglo en su base y su índice para registrar
     * también las variables fuente usadas en ambos.
     */
    private List<String> separarOperandos(String s) {
        List<String> resultado = new ArrayList<>();
        separarOperandos(s, resultado);
        return resultado;
    }

    private void separarOperandos(String s, List<String> resultado) {
        if (s == null) return;
        int abre = s.indexOf('[');
        if (abre >= 0 && s.endsWith("]")) {
            separarOperandos(s.substring(0, abre), resultado);
            separarOperandos(s.substring(abre + 1, s.length() - 1), resultado);
            return;
        }
        resultado.add(s);
    }

    private void asignarParametro(String s, String fn, int indice,
                                  Map<String, Integer> siguientes) {
        if (!esVariable(s) || fn == null) return;
        int offset = 2 + Math.max(indice, 0);
        offsets.putIfAbsent(s, offset);
        parametrosPorFuncion
                .computeIfAbsent(fn, ignorado -> new TreeMap<>())
                .putIfAbsent(indice, offset);
        String scope = scope(fn);
        siguientes.put(scope, Math.max(siguientes.getOrDefault(scope, inicioMarco(fn)), offset + 1));
    }

    private void asignar(String s, String fn, Map<String, Integer> siguientes) {
        if (s == null) return;
        for (String operando : separarOperandos(s)) {
            asignarSimple(operando, fn, siguientes);
        }
    }

    private void asignarSimple(String s, String fn, Map<String, Integer> siguientes) {
        if (s == null) return;
        if (TEMPORAL.matcher(s).matches()) {
            asignarTemporal(s, fn, siguientes);
            return;
        }
        if (!esVariable(s) || offsets.containsKey(s)) return;
        String scope = scope(fn);
        int inicio = inicioMarco(fn);
        int offset = siguientes.getOrDefault(scope, inicio);
        offsets.put(s, offset);
        siguientes.put(scope, offset + 1);
    }

    /**
     * Los temporales de funciones no principales viven en su marco de pila:
     * así las llamadas recursivas no comparten ni pisan sus valores.
     */
    private void asignarTemporal(String temporal, String fn, Map<String, Integer> siguientes) {
        if (fn == null || esMain(fn)) return;
        Map<String, Integer> temporales = temporalesPorFuncion
                .computeIfAbsent(fn, ignorado -> new LinkedHashMap<>());
        if (temporales.containsKey(temporal)) return;
        String scope = scope(fn);
        int offset = siguientes.getOrDefault(scope, inicioMarco(fn));
        temporales.put(temporal, offset);
        siguientes.put(scope, offset + 1);
    }

    private boolean esVariable(String s) {
        if (s == null || "null".equals(s) || "SALTO".equals(s)) return false;
        if (esLiteral(s)) return false;
        if (TEMPORAL.matcher(s).matches() || ETIQUETA.matcher(s).matches()) return false;
        if (s.startsWith("*")) return false;
        return true;
    }

    private boolean esLiteral(String s) {
        if (s.equals("true") || s.equals("false")) return true;
        if (s.startsWith("\"") || s.startsWith("'")) return true;
        if (s.matches("-?\\d+")) return true;
        if (s.matches("-?\\d+\\.\\d+")) return true;
        return false;
    }

    private String scope(String fn) {
        return fn == null || esMain(fn) ? "_M" : fn;
    }

    private int inicioMarco(String fn) {
        return fn == null || esMain(fn) ? cantidadGlobales : 2;
    }

    private boolean esMain(String fn) {
        return fn != null && ("main".equals(fn) || fn.startsWith("main_"));
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    public int offsetDe(String var) {
        return offsets.getOrDefault(var, 0);
    }

    public Map<String, Integer> getOffsets() {
        return offsets;
    }

    public Integer offsetTemporal(String funcion, String temporal) {
        if (funcion == null || temporal == null) return null;
        Map<String, Integer> temporales = temporalesPorFuncion.get(funcion);
        return temporales == null ? null : temporales.get(temporal);
    }

    public List<Integer> offsetsParametros(String funcion) {
        Map<Integer, Integer> parametros = parametrosPorFuncion.get(funcion);
        if (parametros == null) return List.of();
        return List.copyOf(parametros.values());
    }

    public int cantidadParametros(String funcion) {
        Map<Integer, Integer> parametros = parametrosPorFuncion.get(funcion);
        return parametros == null ? 0 : parametros.size();
    }

    public int tamanioMarco(String fn) {
        String scope = scope(fn);
        int inicio = inicioMarco(fn);
        return Math.max(inicio, tamanioMarcos.getOrDefault(scope, inicio));
    }

    public String emitirPlan() {
        StringBuilder sb = new StringBuilder();
        sb.append("/* --- Stack plan --- */\n");
        for (Map.Entry<String, Integer> e : offsets.entrySet()) {
            sb.append(String.format("/*  stack[%3d]  %s */\n", e.getValue(), e.getKey()));
        }
        return sb.toString();
    }
}
