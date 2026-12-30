package org.giov.intermediatecode.format;

import org.giov.intermediatecode.tac.Cuadrupla;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Formateador3CD {

    private static final Pattern TEMPORAL = Pattern.compile("(?<![\\w$])t\\d+(?![\\w$])");

    private final List<Cuadrupla> cuadruplas;
    private final StringBuilder codigo = new StringBuilder();
    private final Set<String> globales = new LinkedHashSet<>();
    private Set<String> temporalesUsados = new LinkedHashSet<>();
    private String cuerpo = "";

    public Formateador3CD(List<Cuadrupla> cuadruplas) {
        this.cuadruplas = cuadruplas;
    }

    //  Punto de entrada
    public String generar() {
        codigo.setLength(0);
        globales.clear();

        cuerpo = construirCuerpo();
        temporalesUsados = extraerTemporales(cuerpo);
        analizarGlobales();

        generarEncabezado();
        generarSeccionStack();
        generarCuerpo();
        generarFinal();
        return codigo.toString();
    }

    public void generar(List<Cuadrupla> lista) {
        for (Cuadrupla c : lista) {
            StringBuilder sb = new StringBuilder();
            emitirEnBuffer(sb, c);
            codigo.append(sb);
        }
    }

    public String getCodigo() {
        return codigo.toString();
    }

    /**
     * Para el futuro GeneradorStack.
     */
    public Set<String> getGlobales() {
        return Collections.unmodifiableSet(globales);
    }

    /**
     * Para el futuro GeneradorStack: sólo los temporales que aparecen en el 3CD.
     */
    public Set<String> getTemporalesUsados() {
        return Collections.unmodifiableSet(temporalesUsados);
    }

    //  Construcción del cuerpo (sólo formatea, sin transformar las instrucciones)
    private String construirCuerpo() {
        StringBuilder sb = new StringBuilder();
        for (Cuadrupla c : cuadruplas) {
            emitirEnBuffer(sb, c);
        }
        return sb.toString();
    }

    private void emitirEnBuffer(StringBuilder sb, Cuadrupla c) {
        String op = c.op();
        String r = norm(c.resultado());
        String a1 = norm(c.arg1());
        String a2 = norm(c.arg2());

        switch (op) {
            case "+", "-", "*", "/", "%", "==", "!=", "<", ">", "<=", ">=", "===", "&&", "||" ->
                    line(sb, r + " = " + a1 + " " + op + " " + a2);
            case "!" -> line(sb, r + " = !" + a1);
            case "convert" -> line(sb, r + " = convert " + a1 + ", " + a2);
            case "concat" -> line(sb, r + " = concat " + a1 + ", " + a2);
            case "=" -> line(sb, r + " = " + a1);
            case "label" -> sb.append(r).append(":\n");
            case "goto" -> line(sb, "goto " + r);
            case "ifFalse" -> line(sb, "ifFalse " + a1 + " goto " + r);
            case "ifTrue" -> line(sb, "ifTrue " + a1 + " goto " + r);
            case "print" -> line(sb, "print " + a1);
            case "println" -> line(sb, "println");
            case "SCAN_INT", "SCAN_FLOAT", "SCAN_CHAR", "SCAN_TEXT" ->
                    line(sb, op + " " + r);
            case "read" -> line(sb, r + " = read");
            case "func_begin" -> sb.append("\nfunc ").append(a1).append(":\n");
            case "func_end" -> sb.append("endfunc ").append(a1).append("\n");
            case "param_decl" -> line(sb, "param_decl " + a1 + ", " + a2);
            case "arg" -> line(sb, "param " + a1 + ", " + a2);
            case "return" -> line(sb, esNulo(c.arg1()) ? "return" : "return " + a1);
            case "call" -> line(sb,
                    (esNulo(c.resultado()) ? "" : r + " = ") + "call " + a1 + ", " + a2);
            case "new" -> line(sb, r + " = new " + a1
                    + (esNulo(c.arg2()) ? "" : ", " + a2));
            case "new_array" -> line(sb, r + " = new_array " + a1 + ", " + a2);
            case "new_array_init" -> line(sb, r + " = new_array_init " + a1);
            case "load_index" -> line(sb, r + " = " + a1 + "[" + a2 + "]");
            case "check_index" -> line(sb, "check_index " + a1 + ", " + a2);
            case "get_field" -> line(sb, r + " = " + a1 + "." + a2);
            case "index_addr" -> line(sb, r + " = &" + a1 + "[" + a2 + "]");
            case "field_addr" -> line(sb, r + " = &" + a1 + "." + a2);
            case "store" -> line(sb, "*" + r + " = " + a1);
            default -> line(sb, "; Error C3D: operación no soportada: "
                    + op + " " + a1 + " " + a2 + " -> " + r);
        }
    }

    //  Análisis

    private Set<String> extraerTemporales(String texto) {
        Set<String> set = new LinkedHashSet<>();
        Matcher m = TEMPORAL.matcher(texto);
        while (m.find()) set.add(m.group());
        return set;
    }

    private void analizarGlobales() {
        for (Cuadrupla c : cuadruplas) {
            registrarGlobal(c.resultado());
            registrarGlobal(c.arg1());
            registrarGlobal(c.arg2());
        }
    }

    private void registrarGlobal(String s) {
        if (s == null || s.equals("null") || esLiteral(s)) return;
        if (s.matches("t\\d+")) return;
        if (s.matches("L\\d+")) return;
        int indice = s.indexOf('[');
        String base = indice >= 0 ? s.substring(0, indice) : s;
        if (!base.matches(".*\\$.*\\$\\d+")) return;
        globales.add(base);
    }

    private boolean esLiteral(String s) {
        if (s.equals("true") || s.equals("false")) return true;
        if (s.startsWith("\"") || s.startsWith("'")) return true;
        if (s.matches("-?\\d+")) return true;
        if (s.matches("-?\\d+\\.\\d+")) return true;
        return false;
    }

    //  Secciones del 3CD

    private void generarEncabezado() {
        codigo.append("; =============================================\n");
        codigo.append("; 3CD generado por Formateador3CD\n");
        codigo.append("; =============================================\n\n");
    }

    private void generarSeccionStack() {
        // Globales / locales → los consumirá GeneradorStack
        if (!globales.isEmpty()) {
            codigo.append("; --- Stack: variables y globales ---\n");
            codigo.append("; ").append(String.join(", ", globales)).append("\n\n");
        }

        // Sólo los temporales que realmente aparecen en el cuerpo
        if (!temporalesUsados.isEmpty()) {
            codigo.append("; --- Stack: temporales usados ---\n");
            codigo.append("; ").append(String.join(", ", temporalesUsados)).append("\n\n");
        }
    }

    private void generarCuerpo() {
        codigo.append("; --- Instrucciones ---\n");
        codigo.append(cuerpo).append("\n");
    }

    private void generarFinal() {
        codigo.append("; =============================================\n");
        codigo.append("; Fin del 3CD\n");
        codigo.append("; =============================================\n");
    }

    private boolean esNulo(String s) {
        return s == null || s.equals("null");
    }

    private String norm(String s) {
        if (s == null) return "null";
        if (s.equals("true")) return "1";
        if (s.equals("false")) return "0";
        return s;
    }

    private void line(StringBuilder sb, String s) {
        sb.append("    ").append(s).append("\n");
    }
}
