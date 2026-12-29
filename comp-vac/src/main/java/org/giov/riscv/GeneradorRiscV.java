package org.giov.riscv;

import org.giov.ri.c.GeneradorStack;
import org.giov.ri.cuadrupla.Cuadrupla;
import org.giov.semantico.ColeccionContext;
import org.giov.sym.Scope;
import org.giov.sym.Simbolo;
import org.giov.tipos.Clase;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Genera ensamblador RV32F para RARS a partir de las cuádruplas TAC.
 */
public final class GeneradorRiscV {

    private static final Pattern TEMPORAL = Pattern.compile("^t\\d+$");
    private static final Pattern TEMPORAL_EN_OPERANDO = Pattern.compile("(?<![\\w$])t\\d+(?![\\w$])");
    private static final int TAMANO_MEMORIA_CELDAS = 100_000;

    private final List<Cuadrupla> cuadruplas;
    private final ColeccionContext contexto;
    private final GeneradorStack stack;
    private final Map<String, String> tipos = new LinkedHashMap<>();
    private final Map<String, String> tiposVariablesFuente = new LinkedHashMap<>();
    private final Map<String, Map<Integer, String>> parametros = new LinkedHashMap<>();
    private final Map<String, String> retornosFuncion = new LinkedHashMap<>();
    private final Map<String, String> retornosConocidos = new LinkedHashMap<>();
    private final Map<String, String> etiquetasFuncion = new LinkedHashMap<>();
    private final Map<String, String> temporalesMain = new LinkedHashMap<>();
    private final Map<String, Integer> offsetsCampos = new LinkedHashMap<>();
    private final TreeMap<Integer, String> argumentos = new TreeMap<>();

    private final StringBuilder datos = new StringBuilder();
    private final StringBuilder principal = new StringBuilder();
    private final Map<String, StringBuilder> funciones = new LinkedHashMap<>();
    private StringBuilder cuerpo;
    private String funcionActual;
    private boolean dentroDeFuncion;
    private int siguienteEtiqueta;
    private boolean usaTextoEntrada;
    private boolean usaFormatoNumero;

    public GeneradorRiscV(List<Cuadrupla> cuadruplas) {
        this(cuadruplas, null);
    }

    public GeneradorRiscV(List<Cuadrupla> cuadruplas, ColeccionContext contexto) {
        this.cuadruplas = List.copyOf(Objects.requireNonNull(cuadruplas));
        this.contexto = contexto;
        this.stack = new GeneradorStack(this.cuadruplas);
        recolectarFirmas();
        recolectarTiposContexto();
        analizarTipos();
        recolectarOffsetsCampos();
        recolectarTemporalesMain();
    }

    public String traducir() {
        reiniciarEstado();
        emitirDatos();
        cuerpo = principal;

        for (Cuadrupla cuadrupla : cuadruplas) {
            if ("func_begin".equals(cuadrupla.op())) {
                iniciarFuncion(cuadrupla.arg1());
                continue;
            }
            if ("func_end".equals(cuadrupla.op())) {
                terminarFuncion();
                continue;
            }
            if ("param_decl".equals(cuadrupla.op())) continue;
            emitir(cuadrupla);
        }
        if (dentroDeFuncion) terminarFuncion();

        StringBuilder ensamblador = new StringBuilder();
        ensamblador.append(datos);
        ensamblador.append("\n.text\n.globl main\nmain:\n")
                .append("    li s0, 0\n")
                .append("    li s1, 0\n")
                .append("    j __programa_principal\n");
        for (StringBuilder funcion : funciones.values()) ensamblador.append(funcion);
        ensamblador.append("__programa_principal:\n").append(principal)
                .append("    li a7, 10\n")
                .append("    ecall\n");
        emitirRutinaFormatoNumero(ensamblador);
        return ensamblador.toString();
    }

    private void reiniciarEstado() {
        datos.setLength(0);
        principal.setLength(0);
        funciones.clear();
        argumentos.clear();
        cuerpo = principal;
        funcionActual = null;
        dentroDeFuncion = false;
        siguienteEtiqueta = 0;
        usaTextoEntrada = cuadruplas.stream().anyMatch(c -> "SCAN_TEXT".equals(c.op()));
        usaFormatoNumero = cuadruplas.stream().anyMatch(c -> "concat".equals(c.op()));
    }

    private void recolectarFirmas() {
        String funcion = null;
        for (Cuadrupla cuadrupla : cuadruplas) {
            if ("func_begin".equals(cuadrupla.op())) {
                funcion = cuadrupla.arg1();
                if (!esMain(funcion) && funcion != null) {
                    etiquetasFuncion.putIfAbsent(funcion, nombreEtiquetaFuncion(funcion));
                }
            } else if ("func_end".equals(cuadrupla.op())) {
                funcion = null;
            } else if ("param_decl".equals(cuadrupla.op()) && funcion != null) {
                parametros.computeIfAbsent(funcion, ignorado -> new TreeMap<>())
                        .put(parseInt(cuadrupla.arg1()), cuadrupla.arg2());
            }
        }
    }

    private void recolectarTiposContexto() {
        if (contexto == null || contexto.tablaSimbolos().getScopeGlobal() == null) return;
        recolectarTiposContexto(contexto.tablaSimbolos().getScopeGlobal());
    }

    private void recolectarTiposContexto(Scope scope) {
        for (String nombre : scope.simbolos().keySet()) {
            for (Simbolo simbolo : scope.todos(nombre)) {
                if (simbolo.getTipo() == null) continue;
                String tipo = normalizarTipo(simbolo.getTipo().getNombre());
                tiposVariablesFuente.putIfAbsent(simbolo.getNombre(), tipo);
                if (simbolo.esFuncion()) {
                    retornosConocidos.putIfAbsent(firmaFuncion(simbolo), tipo);
                }
            }
        }
        for (Scope hijo : scope.hijos()) recolectarTiposContexto(hijo);
    }

    private void analizarTipos() {
        for (int iteracion = 0; iteracion < 16; iteracion++) {
            boolean cambio = false;
            String funcion = null;
            Map<Integer, String> argumentosLlamada = new TreeMap<>();
            for (Cuadrupla cuadrupla : cuadruplas) {
                String op = cuadrupla.op();
                String a1 = cuadrupla.arg1();
                String a2 = cuadrupla.arg2();
                String resultado = cuadrupla.resultado();
                switch (op) {
                    case "func_begin" -> {
                        funcion = a1;
                        argumentosLlamada.clear();
                    }
                    case "func_end" -> {
                        funcion = null;
                        argumentosLlamada.clear();
                    }
                    case "param_decl" -> {
                    }
                    case "arg" -> argumentosLlamada.put(parseInt(a1), tipoDe(a2));
                    case "=" -> cambio |= propagarTipo(resultado, tipoDe(a1));
                    case "SCAN_INT" -> cambio |= fijarTipo(resultado, "int");
                    case "SCAN_FLOAT" -> cambio |= fijarTipo(resultado, "double");
                    case "SCAN_CHAR" -> cambio |= fijarTipo(resultado, "char");
                    case "SCAN_TEXT" -> cambio |= fijarTipo(resultado, "String");
                    case "concat" -> cambio |= fijarTipo(resultado, "String");
                    case "new" -> cambio |= fijarTipo(resultado,
                            a2 == null ? a1 : "array");
                    case "new_array", "new_array_init" -> cambio |= fijarTipo(resultado, "array");
                    case "convert" -> cambio |= fijarTipo(resultado, normalizarTipo(a2));
                    case "!", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                            cambio |= fijarTipo(resultado, "bool");
                    case "+", "-", "*", "/", "%" -> {
                        String izq = tipoDe(a1);
                        String der = tipoDe(a2);
                        String tipo = "double".equals(izq) || "double".equals(der) ? "double" :
                                (izq == null ? der : izq);
                        cambio |= fijarTipo(resultado, tipo);
                    }
                    case "get_field" -> cambio |= fijarTipo(resultado,
                            tipoCampo(tipoDe(a1), a2));
                    case "return" -> {
                        if (funcion != null && a1 != null) {
                            String tipo = tipoDe(a1);
                            if (tipo != null && !Objects.equals(retornosFuncion.get(funcion), tipo)) {
                                retornosFuncion.put(funcion, tipo);
                                cambio = true;
                            }
                        }
                    }
                    case "call" -> {
                        String llamada = resolverFuncion(a1);
                        String tipoRetorno = retornosFuncion.get(llamada);
                        if (tipoRetorno == null) tipoRetorno = retornosConocidos.get(llamada);
                        cambio |= fijarTipo(resultado, tipoRetorno);
                        Map<Integer, String> params = parametros.get(llamada);
                        if (params != null) {
                            for (Map.Entry<Integer, String> parametro : params.entrySet()) {
                                cambio |= fijarTipo(parametro.getValue(),
                                        argumentosLlamada.get(parametro.getKey()));
                            }
                        }
                        argumentosLlamada.clear();
                    }
                    default -> {
                    }
                }
            }
            if (!cambio) break;
        }
    }

    private boolean propagarTipo(String destino, String origen) {
        if (destino == null || origen == null) return false;
        if (fijarTipo(destino, origen)) return true;
        return false;
    }

    private boolean fijarTipo(String operando, String tipo) {
        if (operando == null || tipo == null || "null".equals(tipo)) return false;
        String actual = tipos.get(operando);
        if (actual != null && !"?".equals(actual)) return false;
        tipos.put(operando, normalizarTipo(tipo));
        return true;
    }

    private String tipoDe(String operando) {
        if (operando == null) return null;
        String tipo = tipos.get(operando);
        if (tipo != null) return tipo;
        if (operando.equals("true") || operando.equals("false")) return "bool";
        if (esLiteralCadena(operando)) return "String";
        if (esLiteralCaracter(operando)) return "char";
        if (operando.matches("[-+]?\\d+")) return "int";
        if (operando.matches("[-+]?(?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?")
                && operando.matches(".*[.eE].*")) return "double";
        if (operando.startsWith("*") || operando.indexOf('[') > 0) return null;
        String[] partes = operando.split("\\$");
        if (partes.length >= 2) {
            String nombre = partes[partes.length - 2];
            return tiposVariablesFuente.get(nombre);
        }
        return tiposVariablesFuente.get(operando);
    }

    private void recolectarOffsetsCampos() {
        if (contexto == null) return;
        for (var filaTipo : contexto.tablaTipos().aFilaDeTabla()) {
            String nombreTipo = filaTipo.tipo();
            Tipo tipo = contexto.tablaTipos().get(nombreTipo);
            if (!(tipo instanceof TipoCompuesto compuesto)) continue;
            int offset = 0;
            for (String campo : compuesto.nombresCampos()) {
                offsetsCampos.put(nombreTipo + "$" + campo, offset++);
            }
        }
    }

    private void recolectarTemporalesMain() {
        String funcion = null;
        for (Cuadrupla cuadrupla : cuadruplas) {
            if ("func_begin".equals(cuadrupla.op())) {
                funcion = cuadrupla.arg1();
                continue;
            }
            if ("func_end".equals(cuadrupla.op())) {
                funcion = null;
                continue;
            }
            if (!esFuncionPrincipal(funcion)) continue;
            registrarTemporalMain(cuadrupla.resultado());
            registrarTemporalMain(cuadrupla.arg1());
            registrarTemporalMain(cuadrupla.arg2());
        }
    }

    private void registrarTemporalMain(String operando) {
        if (operando == null) return;
        Matcher matcher = TEMPORAL_EN_OPERANDO.matcher(operando);
        while (matcher.find()) {
            String temporal = matcher.group();
            temporalesMain.putIfAbsent(temporal, "__main_" + temporal);
        }
    }

    private void emitirDatos() {
        datos.append(".data\n.align 2\n")
                .append("stack: .space ").append(TAMANO_MEMORIA_CELDAS * 4).append('\n')
                .append("heap: .space ").append(TAMANO_MEMORIA_CELDAS * 4).append('\n')
                .append("__texto_verdadero: .asciz \"verum\"\n")
                .append("__texto_falso: .asciz \"falsus\"\n");
        if (usaTextoEntrada) datos.append("__buffer_entrada: .space 4096\n");
        if (usaFormatoNumero) {
            datos.append("__buffer_numero: .space 64\n")
                    .append("__buffer_reversa: .space 32\n");
        }
        for (String etiqueta : temporalesMain.values()) {
            datos.append(etiqueta).append(": .word 0\n");
        }
    }

    private void iniciarFuncion(String nombre) {
        dentroDeFuncion = true;
        funcionActual = nombre;
        argumentos.clear();
        if (esMain(nombre)) {
            cuerpo = principal;
            return;
        }
        String etiqueta = etiquetasFuncion.computeIfAbsent(nombre, this::nombreEtiquetaFuncion);
        cuerpo = funciones.computeIfAbsent(nombre, ignorado -> new StringBuilder());
        cuerpo.append(etiqueta).append(":\n")
                .append("    addi sp, sp, -16\n")
                .append("    sw ra, 12(sp)\n");
    }

    private void terminarFuncion() {
        if (funcionActual != null && !esMain(funcionActual)) {
            emitirStoreStackOffset(0, "zero");
            cuerpo.append(etiquetaFinFuncion(funcionActual)).append(":\n")
                    .append("    lw ra, 12(sp)\n")
                    .append("    addi sp, sp, 16\n")
                    .append("    ret\n");
        }
        funcionActual = null;
        dentroDeFuncion = false;
        cuerpo = principal;
        argumentos.clear();
    }

    private void emitir(Cuadrupla cuadrupla) {
        String op = cuadrupla.op();
        String a1 = cuadrupla.arg1();
        String a2 = cuadrupla.arg2();
        String resultado = cuadrupla.resultado();
        switch (op) {
            case "label" -> cuerpo.append(nombreEtiqueta(resultado)).append(":\n");
            case "goto" -> cuerpo.append("    j ").append(nombreEtiqueta(resultado)).append('\n');
            case "ifTrue", "ifFalse" -> emitirRama(op, a1, resultado);
            case "=" -> {
                cargarOperando(a1, "ft0");
                guardarDestino(resultado, "ft0");
            }
            case "+", "-", "*", "/", "%", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                    emitirOperacion(op, resultado, a1, a2);
            case "!" -> emitirNegacion(resultado, a1);
            case "print" -> emitirPrint(a1);
            case "println" -> emitirCaracter(10);
            case "concat" -> emitirConcat(a1, a2, resultado);
            case "new" -> emitirNuevo(resultado, a1, a2);
            case "new_array" -> emitirNuevoArreglo(resultado, a2);
            case "new_array_init" -> emitirNuevoArregloInicializado(resultado, a1);
            case "index_addr" -> emitirDireccionIndice(resultado, a1, a2);
            case "load_index" -> emitirCargaIndice(resultado, a1, a2);
            case "field_addr" -> emitirDireccionCampo(resultado, a1, a2);
            case "get_field" -> emitirCargaCampo(resultado, a1, a2);
            case "store" -> emitirStore(resultado, a1);
            case "arg" -> argumentos.put(parseInt(a1), a2);
            case "call" -> emitirLlamada(a1, resultado, a2);
            case "return" -> emitirRetorno(a1);
            case "convert" -> emitirConversion(resultado, a1, a2);
            case "SCAN_INT", "SCAN_FLOAT", "SCAN_CHAR", "SCAN_TEXT" -> emitirLectura(op, resultado);
            case "read" -> emitirLectura("SCAN_FLOAT", resultado);
            case "check_index" -> {
            }
            default -> throw new IllegalArgumentException("Operación TAC no soportada por RISC-V: " + op);
        }
    }

    private void emitirOperacion(String op, String resultado, String a1, String a2) {
        if (("+".equals(op) || "-".equals(op)) && a2 == null) {
            cargarOperando(a1, "ft0");
            if ("-".equals(op)) cuerpo.append("    fneg.s ft0, ft0\n");
            guardarDestino(resultado, "ft0");
            return;
        }
        if (("==".equals(op) || "===".equals(op) || "!=".equals(op))
                && ("String".equals(tipoDe(a1)) || "String".equals(tipoDe(a2)))) {
            emitirIgualdadCadenas(op, resultado, a1, a2);
            return;
        }
        cargarOperando(a1, "ft0");
        cargarOperando(a2, "ft1");
        switch (op) {
            case "+" -> cuerpo.append("    fadd.s ft2, ft0, ft1\n");
            case "-" -> cuerpo.append("    fsub.s ft2, ft0, ft1\n");
            case "*" -> cuerpo.append("    fmul.s ft2, ft0, ft1\n");
            case "/" -> {
                if (esTipoEntero(tipoDe(a1)) && esTipoEntero(tipoDe(a2))) {
                    cuerpo.append("    fcvt.w.s t0, ft0, rtz\n")
                            .append("    fcvt.w.s t1, ft1, rtz\n")
                            .append("    div t2, t0, t1\n")
                            .append("    fcvt.s.w ft2, t2\n");
                } else {
                    cuerpo.append("    fdiv.s ft2, ft0, ft1\n");
                }
            }
            case "%" -> cuerpo.append("    fcvt.w.s t0, ft0, rtz\n")
                    .append("    fcvt.w.s t1, ft1, rtz\n")
                    .append("    rem t2, t0, t1\n")
                    .append("    fcvt.s.w ft2, t2\n");
            case "==", "===" -> cuerpo.append("    feq.s t2, ft0, ft1\n");
            case "!=" -> cuerpo.append("    feq.s t2, ft0, ft1\n    xori t2, t2, 1\n");
            case "<" -> cuerpo.append("    flt.s t2, ft0, ft1\n");
            case ">" -> cuerpo.append("    flt.s t2, ft1, ft0\n");
            case "<=" -> cuerpo.append("    fle.s t2, ft0, ft1\n");
            case ">=" -> cuerpo.append("    fle.s t2, ft1, ft0\n");
            case "&&" -> cuerpo.append("    fmv.w.x ft2, zero\n")
                    .append("    fmv.w.x ft3, zero\n")
                    .append("    feq.s t0, ft0, ft2\n")
                    .append("    feq.s t1, ft1, ft3\n")
                    .append("    xori t0, t0, 1\n")
                    .append("    xori t1, t1, 1\n")
                    .append("    and t2, t0, t1\n");
            case "||" -> cuerpo.append("    fmv.w.x ft2, zero\n")
                    .append("    fmv.w.x ft3, zero\n")
                    .append("    feq.s t0, ft0, ft2\n")
                    .append("    feq.s t1, ft1, ft3\n")
                    .append("    xori t0, t0, 1\n")
                    .append("    xori t1, t1, 1\n")
                    .append("    or t2, t0, t1\n");
            default -> throw new IllegalArgumentException("Operador RISC-V no soportado: " + op);
        }
        if (List.of("==", "===", "!=", "<", ">", "<=", ">=", "&&", "||").contains(op)) {
            cuerpo.append("    fcvt.s.w ft2, t2\n");
        }
        guardarDestino(resultado, "ft2");
    }

    private void emitirNegacion(String resultado, String operando) {
        cargarOperando(operando, "ft0");
        cuerpo.append("    fmv.w.x ft1, zero\n")
                .append("    feq.s t0, ft0, ft1\n")
                .append("    fcvt.s.w ft2, t0\n");
        guardarDestino(resultado, "ft2");
    }

    private void emitirRama(String op, String condicion, String destino) {
        cargarOperando(condicion, "ft0");
        cuerpo.append("    fmv.w.x ft1, zero\n")
                .append("    feq.s t0, ft0, ft1\n")
                .append("    b").append("ifFalse".equals(op) ? "nez" : "eqz")
                .append(" t0, ").append(nombreEtiqueta(destino)).append('\n');
    }

    private void emitirPrint(String operando) {
        if (operando == null || "SALTO".equals(operando)) {
            emitirCaracter(10);
            return;
        }
        String tipo = tipoDe(operando);
        if (esLiteralCadena(operando) || "String".equals(tipo)) {
            if (esLiteralCadena(operando)) {
                int id = nuevaEtiqueta();
                materializarCadena(operando, "ft0");
                emitirPrintHeap("ft0", id);
            } else {
                cargarOperando(operando, "ft0");
                emitirPrintHeap("ft0", nuevaEtiqueta());
            }
        } else if ("bool".equals(tipo)) {
            cargarOperando(operando, "ft0");
            int id = nuevaEtiqueta();
            String etiquetaVerdadera = "__print_bool_verdadero_" + id;
            String fin = "__print_bool_fin_" + id;
            cuerpo.append("    fmv.w.x ft1, zero\n")
                    .append("    feq.s t0, ft0, ft1\n")
                    .append("    beqz t0, ").append(etiquetaVerdadera).append('\n');
            cuerpo.append("    la a0, __texto_falso\n    li a7, 4\n    ecall\n")
                    .append("    j ").append(fin).append('\n')
                    .append(etiquetaVerdadera).append(":\n")
                    .append("    la a0, __texto_verdadero\n    li a7, 4\n    ecall\n")
                    .append(fin).append(":\n");
        } else if ("char".equals(tipo) || esLiteralCaracter(operando)) {
            cargarOperando(operando, "ft0");
            cuerpo.append("    fcvt.w.s a0, ft0, rtz\n    li a7, 11\n    ecall\n");
        } else if ("double".equals(tipo)) {
            cargarOperando(operando, "ft0");
            cuerpo.append("    fmv.s fa0, ft0\n    li a7, 2\n    ecall\n");
        } else {
            cargarOperando(operando, "ft0");
            cuerpo.append("    fcvt.w.s a0, ft0, rtz\n    li a7, 1\n    ecall\n");
        }
    }

    private void emitirCaracter(int caracter) {
        cuerpo.append("    li a0, ").append(caracter).append("\n")
                .append("    li a7, 11\n    ecall\n");
    }

    private void emitirPrintHeap(String punteroFloat, int id) {
        String inicio = "__print_heap_inicio_" + id;
        String fin = "__print_heap_fin_" + id;
        cuerpo.append("    fcvt.w.s t0, ").append(punteroFloat).append(", rtz\n")
                .append(inicio).append(":\n")
                .append("    slli t1, t0, 2\n    la t2, heap\n    add t2, t2, t1\n")
                .append("    flw ft1, 0(t2)\n    fcvt.w.s a0, ft1, rtz\n")
                .append("    beqz a0, ").append(fin).append('\n')
                .append("    li a7, 11\n    ecall\n")
                .append("    addi t0, t0, 1\n    j ").append(inicio).append('\n')
                .append(fin).append(":\n");
    }

    private void emitirConcat(String izquierda, String derecha, String resultado) {
        // The result pointer is captured before either operand is copied into the heap.
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        guardarDestino(resultado, "ft0");
        emitirAnexarCadena(izquierda);
        emitirAnexarCadena(derecha);
        guardarCeldaHeap("s1", "zero");
        cuerpo.append("    addi s1, s1, 1\n");
    }

    private void emitirAnexarCadena(String operando) {
        if (esLiteralCadena(operando)) {
            byte[] bytes = decodificar(operando).getBytes(StandardCharsets.UTF_8);
            for (byte caracter : bytes) {
                cuerpo.append("    li t0, ").append(caracter & 0xff).append('\n')
                        .append("    fcvt.s.w ft5, t0\n");
                guardarCeldaHeap("s1", "ft5");
                cuerpo.append("    addi s1, s1, 1\n");
            }
            return;
        }
        String tipo = tipoDe(operando);
        if ("String".equals(tipo) || tipo == null && !esLiteralCaracter(operando)) {
            cargarOperando(operando, "ft5");
            int id = nuevaEtiqueta();
            String inicio = "__concat_copia_" + id;
            String fin = "__concat_copia_fin_" + id;
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n")
                    .append(inicio).append(":\n")
                    .append("    slli t1, t0, 2\n    la t2, heap\n    add t2, t2, t1\n")
                    .append("    flw ft6, 0(t2)\n    fcvt.w.s t3, ft6, rtz\n")
                    .append("    beqz t3, ").append(fin).append('\n');
            guardarCeldaHeap("s1", "ft6");
            cuerpo.append("    addi s1, s1, 1\n    addi t0, t0, 1\n    j ")
                    .append(inicio).append('\n').append(fin).append(":\n");
            return;
        }
        if ("char".equals(tipo) || esLiteralCaracter(operando)) {
            cargarOperando(operando, "ft5");
            guardarCeldaHeap("s1", "ft5");
            cuerpo.append("    addi s1, s1, 1\n");
            return;
        }
        if (!usaFormatoNumero) {
            throw new IllegalArgumentException("No se puede concatenar el operando TAC: " + operando);
        }
        emitirFormatoNumero(operando);
    }

    private void emitirFormatoNumero(String operando) {
        cargarOperando(operando, "ft5");
        cuerpo.append("    fmv.s fa0, ft5\n")
                .append("    addi sp, sp, -16\n    sw ra, 12(sp)\n")
                .append("    jal ra, __append_float_string\n")
                .append("    lw ra, 12(sp)\n    addi sp, sp, 16\n");
    }

    private void emitirRutinaFormatoNumero(StringBuilder ensamblador) {
        if (!usaFormatoNumero) return;
        ensamblador.append("\n__append_float_string:\n")
                .append("    addi sp, sp, -16\n    sw ra, 12(sp)\n")
                .append("    fmv.s ft0, fa0\n    fmv.w.x ft1, zero\n    flt.s t0, ft0, ft1\n")
                .append("    beqz t0, __append_float_positive\n    fneg.s ft0, ft0\n")
                .append("    li a0, 45\n    fcvt.s.w ft1, a0\n    slli t4, s1, 2\n")
                .append("    la t5, heap\n    add t5, t5, t4\n    fsw ft1, 0(t5)\n    addi s1, s1, 1\n")
                .append("__append_float_positive:\n    fcvt.w.s t1, ft0, rtz\n")
                .append("    fcvt.s.w ft1, t1\n    fsub.s ft2, ft0, ft1\n")
                .append("    la t2, __buffer_reversa\n    li t3, 0\n")
                .append("__append_float_digits:\n    li t4, 10\n    remu t5, t1, t4\n    divu t1, t1, t4\n")
                .append("    addi t5, t5, 48\n    add t6, t2, t3\n    sb t5, 0(t6)\n")
                .append("    addi t3, t3, 1\n    bnez t1, __append_float_digits\n")
                .append("    addi t3, t3, -1\n")
                .append("__append_float_integer_copy:\n    bltz t3, __append_float_fraction\n")
                .append("    add t6, t2, t3\n    lbu a0, 0(t6)\n    fcvt.s.w ft1, a0\n")
                .append("    slli t4, s1, 2\n    la t5, heap\n    add t5, t5, t4\n")
                .append("    fsw ft1, 0(t5)\n    addi s1, s1, 1\n    addi t3, t3, -1\n")
                .append("    j __append_float_integer_copy\n")
                .append("__append_float_fraction:\n    li t1, 1000000\n    fcvt.s.w ft1, t1\n")
                .append("    fmul.s ft2, ft2, ft1\n    fcvt.w.s t1, ft2, rtz\n")
                .append("    beqz t1, __append_float_done\n    li t2, 100000\n    li t3, 0\n")
                .append("__append_float_fraction_digits:\n    divu t4, t1, t2\n    remu t1, t1, t2\n")
                .append("    addi t4, t4, 48\n    la t5, __buffer_numero\n    add t5, t5, t3\n")
                .append("    sb t4, 0(t5)\n    li t4, 10\n    divu t2, t2, t4\n")
                .append("    addi t3, t3, 1\n    li t4, 6\n    blt t3, t4, __append_float_fraction_digits\n")
                .append("    li t3, 6\n")
                .append("__append_float_trim_zeroes:\n    addi t3, t3, -1\n    la t5, __buffer_numero\n")
                .append("    add t5, t5, t3\n    lbu t4, 0(t5)\n    li t5, 48\n")
                .append("    bne t4, t5, __append_float_decimal_point\n    bnez t3, __append_float_trim_zeroes\n")
                .append("    j __append_float_done\n")
                .append("__append_float_decimal_point:\n    addi t3, t3, 1\n    li a0, 46\n    fcvt.s.w ft1, a0\n")
                .append("    slli t4, s1, 2\n    la t5, heap\n    add t5, t5, t4\n")
                .append("    fsw ft1, 0(t5)\n    addi s1, s1, 1\n    li t4, 0\n")
                .append("__append_float_fraction_copy:\n    beq t4, t3, __append_float_done\n")
                .append("    la t5, __buffer_numero\n    add t5, t5, t4\n    lbu a0, 0(t5)\n")
                .append("    fcvt.s.w ft1, a0\n    slli t5, s1, 2\n    la t6, heap\n")
                .append("    add t6, t6, t5\n    fsw ft1, 0(t6)\n    addi s1, s1, 1\n")
                .append("    addi t4, t4, 1\n    j __append_float_fraction_copy\n")
                .append("__append_float_done:\n    lw ra, 12(sp)\n    addi sp, sp, 16\n    ret\n");
    }

    private void materializarCadena(String literal, String destino) {
        cuerpo.append("    fcvt.s.w ").append(destino).append(", s1\n");
        for (byte caracter : decodificar(literal).getBytes(StandardCharsets.UTF_8)) {
            cuerpo.append("    li t0, ").append(caracter & 0xff).append('\n')
                    .append("    fcvt.s.w ft5, t0\n");
            guardarCeldaHeap("s1", "ft5");
            cuerpo.append("    addi s1, s1, 1\n");
        }
        guardarCeldaHeap("s1", "zero");
        cuerpo.append("    addi s1, s1, 1\n");
    }

    private void emitirIgualdadCadenas(String op, String resultado, String a1, String a2) {
        cargarOperando(a1, "ft0");
        cargarOperando(a2, "ft1");
        int id = nuevaEtiqueta();
        String inicio = "__igual_cadena_" + id;
        String distintos = "__igual_cadena_distinta_" + id;
        String fin = "__igual_cadena_fin_" + id;
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    fcvt.w.s t1, ft1, rtz\n")
                .append(inicio).append(":\n")
                .append("    slli t2, t0, 2\n    la t3, heap\n    add t3, t3, t2\n")
                .append("    flw ft2, 0(t3)\n    fcvt.w.s t4, ft2, rtz\n")
                .append("    slli t2, t1, 2\n    la t3, heap\n    add t3, t3, t2\n")
                .append("    flw ft3, 0(t3)\n    fcvt.w.s t5, ft3, rtz\n")
                .append("    bne t4, t5, ").append(distintos).append('\n')
                .append("    beqz t4, ").append(fin).append('\n')
                .append("    addi t0, t0, 1\n    addi t1, t1, 1\n    j ").append(inicio).append('\n')
                .append(distintos).append(":\n");
        cuerpo.append("    li t2, ").append("!=".equals(op) ? 1 : 0).append('\n')
                .append("    j ").append(fin).append("_valor\n")
                .append(fin).append(":\n")
                .append("    li t2, ").append("!=".equals(op) ? 0 : 1).append('\n')
                .append(fin).append("_valor:\n    fcvt.s.w ft2, t2\n");
        guardarDestino(resultado, "ft2");
    }

    private void emitirNuevo(String resultado, String tipo, String tamano) {
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        guardarDestino(resultado, "ft0");
        if (tamano != null) {
            cargarOperando(tamano, "ft0");
            cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    add s1, s1, t0\n");
        } else {
            int cantidad = tamanoTipoCompuesto(tipo);
            cuerpo.append("    addi s1, s1, ").append(cantidad).append('\n');
        }
        argumentos.clear();
    }

    private void emitirNuevoArreglo(String resultado, String cantidadDimensiones) {
        int cantidad = Math.max(parseInt(cantidadDimensiones), 0);
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        guardarDestino(resultado, "ft0");
        cuerpo.append("    li t0, ").append(cantidad == 0 ? 0 : 1).append('\n');
        for (int i = 0; i < cantidad; i++) {
            cargarOperando(argumentos.getOrDefault(i, "0"), "ft5");
            cuerpo.append("    fcvt.w.s t1, ft5, rtz\n    mul t0, t0, t1\n");
        }
        cuerpo.append("    add s1, s1, t0\n");
        argumentos.clear();
    }

    private void emitirNuevoArregloInicializado(String resultado, String tamano) {
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        guardarDestino(resultado, "ft0");
        cargarOperando(tamano == null ? "0" : tamano, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    add s1, s1, t0\n");
    }

    private void emitirDireccionIndice(String resultado, String base, String indice) {
        calcularIndiceHeap(base, indice);
        cuerpo.append("    fcvt.s.w ft0, t2\n");
        guardarDestino(resultado, "ft0");
    }

    private void emitirCargaIndice(String resultado, String base, String indice) {
        calcularIndiceHeap(base, indice);
        cargarCeldaHeap("t2", "ft0");
        guardarDestino(resultado, "ft0");
    }

    private void emitirDireccionCampo(String resultado, String base, String campo) {
        cargarOperando(base, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    li t1, ")
                .append(offsetCampo(tipoDe(base), campo)).append("\n    add t0, t0, t1\n")
                .append("    fcvt.s.w ft0, t0\n");
        guardarDestino(resultado, "ft0");
    }

    private void emitirCargaCampo(String resultado, String base, String campo) {
        cargarOperando(base, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    li t1, ")
                .append(offsetCampo(tipoDe(base), campo)).append("\n    add t0, t0, t1\n");
        cargarCeldaHeap("t0", "ft0");
        guardarDestino(resultado, "ft0");
    }

    private void emitirStore(String direccion, String valor) {
        cargarOperando(valor, "ft0");
        cargarOperando(direccion, "ft5");
        cuerpo.append("    fcvt.w.s t0, ft5, rtz\n");
        guardarCeldaHeap("t0", "ft0");
    }

    private void emitirLlamada(String funcion, String resultado, String cantidadArgumentos) {
        String resuelta = resolverFuncion(funcion);
        int cantidad = Math.max(parseInt(cantidadArgumentos), argumentos.isEmpty() ? 0 : argumentos.lastKey() + 1);
        int bytesTemporal = ((cantidad * 4 + 15) / 16) * 16;
        ajustarSp(-bytesTemporal);
        for (int i = 0; i < cantidad; i++) {
            cargarOperando(argumentos.getOrDefault(i, "0"), "ft0");
            cuerpo.append("    fsw ft0, ").append(i * 4).append("(sp)\n");
        }
        int tamanoMarco = stack.tamanioMarco(funcionActual);
        ajustarP(tamanoMarco);
        List<Integer> offsets = stack.offsetsParametros(resuelta);
        for (int i = 0; i < cantidad; i++) {
            int offset = i < offsets.size() ? offsets.get(i) : 2 + i;
            cuerpo.append("    flw ft0, ").append(i * 4).append("(sp)\n");
            emitirStoreStackOffset(offset, "ft0");
        }
        cuerpo.append("    jal ra, ").append(etiquetasFuncion.getOrDefault(resuelta,
                nombreEtiquetaFuncion(resuelta))).append('\n');
        ajustarP(-tamanoMarco);
        if (resultado != null) {
            if (tamanoMarco >= -2048 && tamanoMarco <= 2047) {
                cuerpo.append("    addi t0, s0, ").append(tamanoMarco).append('\n');
            } else {
                cuerpo.append("    li t0, ").append(tamanoMarco).append("\n    add t0, s0, t0\n");
            }
            cuerpo.append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                    .append("    flw ft0, 0(t0)\n");
            guardarDestino(resultado, "ft0");
        }
        ajustarSp(bytesTemporal);
        argumentos.clear();
    }

    private void emitirRetorno(String valor) {
        if (valor == null) {
            cuerpo.append("    fmv.w.x ft0, zero\n");
        } else {
            cargarOperando(valor, "ft0");
        }
        if (funcionActual == null || esMain(funcionActual)) {
            cuerpo.append("    li a7, 10\n    ecall\n");
        } else {
            emitirStoreStackOffset(0, "ft0");
            cuerpo.append("    j ").append(etiquetaFinFuncion(funcionActual)).append('\n');
        }
    }

    private void emitirConversion(String resultado, String valor, String tipo) {
        cargarOperando(valor, "ft0");
        if (esTipoEntero(normalizarTipo(tipo))) {
            cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    fcvt.s.w ft0, t0\n");
        }
        guardarDestino(resultado, "ft0");
    }

    private void emitirLectura(String op, String destino) {
        switch (op) {
            case "SCAN_INT" -> cuerpo.append("    li a7, 5\n    ecall\n")
                    .append("    fcvt.s.w ft0, a0\n");
            case "SCAN_FLOAT" -> cuerpo.append("    li a7, 6\n    ecall\n")
                    .append("    fmv.s ft0, fa0\n");
            case "SCAN_CHAR" -> cuerpo.append("    li a7, 12\n    ecall\n")
                    .append("    fcvt.s.w ft0, a0\n");
            case "SCAN_TEXT" -> {
                int id = nuevaEtiqueta();
                String inicio = "__leer_texto_" + id;
                String fin = "__leer_texto_fin_" + id;
                cuerpo.append("    la a0, __buffer_entrada\n    li a1, 4096\n    li a7, 8\n    ecall\n")
                        .append("    fcvt.s.w ft0, s1\n");
                guardarDestino(destino, "ft0");
                cuerpo.append("    la t0, __buffer_entrada\n")
                        .append(inicio).append(":\n    lbu t1, 0(t0)\n")
                        .append("    beqz t1, ").append(fin).append('\n')
                        .append("    li t2, 10\n    beq t1, t2, ").append(fin).append('\n')
                        .append("    fcvt.s.w ft5, t1\n");
                guardarCeldaHeap("s1", "ft5");
                cuerpo.append("    addi s1, s1, 1\n    addi t0, t0, 1\n    j ")
                        .append(inicio).append('\n').append(fin).append(":\n");
                guardarCeldaHeap("s1", "zero");
                cuerpo.append("    addi s1, s1, 1\n");
            }
            default -> throw new IllegalArgumentException("Lectura TAC no soportada: " + op);
        }
        if (!"SCAN_TEXT".equals(op)) guardarDestino(destino, "ft0");
    }

    private void cargarOperando(String operando, String registroFloat) {
        if (operando == null || "null".equals(operando)) {
            cuerpo.append("    fmv.w.x ").append(registroFloat).append(", zero\n");
            return;
        }
        if (esLiteralCadena(operando)) {
            materializarCadena(operando, registroFloat);
            return;
        }
        if (esLiteralCaracter(operando)) {
            emitirFloatEntero(registroFloat, codigoCaracter(operando));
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

    private void emitirFloatEntero(String registroFloat, int valor) {
        cuerpo.append("    li t0, ").append(valor).append('\n')
                .append("    fcvt.s.w ").append(registroFloat).append(", t0\n");
    }

    private void cargarVariable(String variable, String registroFloat) {
        String temporalMain = temporalesMain.get(variable);
        if (temporalMain != null && (funcionActual == null || esMain(funcionActual))) {
            cuerpo.append("    la t0, ").append(temporalMain).append('\n')
                    .append("    flw ").append(registroFloat).append(", 0(t0)\n");
            return;
        }
        Integer offsetTemporal = TEMPORAL.matcher(variable).matches()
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

    private void guardarDestino(String destino, String registroFloat) {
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
        if (temporalMain != null && (funcionActual == null || esMain(funcionActual))) {
            cuerpo.append("    la t0, ").append(temporalMain).append('\n')
                    .append("    fsw ").append(registroFloat).append(", 0(t0)\n");
            return;
        }
        Integer offsetTemporal = TEMPORAL.matcher(destino).matches()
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

    private void emitirCargaStackOffset(int offset, String destino) {
        cuerpo.append("    li t0, ").append(offset).append("\n    add t0, t0, s0\n")
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    flw ").append(destino).append(", 0(t0)\n");
    }

    private void emitirStoreStackOffset(int offset, String fuente) {
        cuerpo.append("    li t0, ").append(offset).append("\n    add t0, t0, s0\n")
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    fsw ").append(fuente).append(", 0(t0)\n");
    }

    private void emitirCargaStackAbsoluto(int offset, String destino) {
        cuerpo.append("    li t0, ").append(offset).append('\n')
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    flw ").append(destino).append(", 0(t0)\n");
    }

    private void emitirStoreStackAbsoluto(int offset, String fuente) {
        cuerpo.append("    li t0, ").append(offset).append('\n')
                .append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                .append("    fsw ").append(fuente).append(", 0(t0)\n");
    }

    private void cargarCeldaHeap(String indice, String destino) {
        cuerpo.append("    slli t4, ").append(indice).append(", 2\n")
                .append("    la t5, heap\n    add t5, t5, t4\n")
                .append("    flw ").append(destino).append(", 0(t5)\n");
    }

    private void guardarCeldaHeap(String indice, String fuente) {
        if ("zero".equals(fuente)) {
            cuerpo.append("    fmv.w.x ft6, zero\n");
            fuente = "ft6";
        }
        cuerpo.append("    slli t4, ").append(indice).append(", 2\n")
                .append("    la t5, heap\n    add t5, t5, t4\n")
                .append("    fsw ").append(fuente).append(", 0(t5)\n");
    }

    private void calcularIndiceHeap(String base, String indice) {
        cargarOperando(base, "ft5");
        cargarOperando(indice, "ft6");
        cuerpo.append("    fcvt.w.s t0, ft5, rtz\n    fcvt.w.s t1, ft6, rtz\n    add t2, t0, t1\n");
    }

    private void ajustarSp(int cantidad) {
        if (cantidad == 0) return;
        if (cantidad >= -2048 && cantidad <= 2047) {
            cuerpo.append("    addi sp, sp, ").append(cantidad).append('\n');
        } else {
            cuerpo.append("    li t6, ").append(Math.abs(cantidad)).append('\n')
                    .append(cantidad < 0 ? "    sub sp, sp, t6\n" : "    add sp, sp, t6\n");
        }
    }

    private void ajustarP(int cantidad) {
        if (cantidad >= -2048 && cantidad <= 2047) {
            cuerpo.append("    addi s0, s0, ").append(cantidad).append('\n');
        } else {
            cuerpo.append("    li t6, ").append(Math.abs(cantidad)).append('\n')
                    .append(cantidad < 0 ? "    sub s0, s0, t6\n" : "    add s0, s0, t6\n");
        }
    }

    private String resolverFuncion(String nombre) {
        if (nombre == null) return "funcion";
        if (etiquetasFuncion.containsKey(nombre)) return nombre;
        return etiquetasFuncion.keySet().stream()
                .filter(etiqueta -> etiqueta.startsWith(nombre + "_")
                        || etiqueta.endsWith("::" + nombre)
                        || etiqueta.contains("::" + nombre + "_"))
                .findFirst().orElse(nombre);
    }

    private String firmaFuncion(Simbolo simbolo) {
        String firma = simbolo.getNombre();
        if (!simbolo.getTiposParametros().isEmpty()) {
            firma += "_" + simbolo.getTiposParametros().stream()
                    .map(tipo -> {
                        String nombre = tipo instanceof Clase clase
                                ? clase.getIdentificador() : tipo.getNombre();
                        return nombre.replace("_", "__")
                                .replace(".", "_p_").replace("[", "_l_")
                                .replace("]", "_r_").replace(",", "_c_");
                    })
                    .reduce((izquierda, derecha) -> izquierda + "_" + derecha)
                    .orElse("");
        }
        return simbolo.getClaseDeclarante() == null
                ? firma : simbolo.getClaseDeclarante() + "::" + firma;
    }

    private String nombreEtiquetaFuncion(String funcion) {
        return "fn_" + sanearEtiqueta(funcion == null ? "funcion" : funcion);
    }

    private String etiquetaFinFuncion(String funcion) {
        return "__fin_" + sanearEtiqueta(funcion == null ? "funcion" : funcion);
    }

    private String nombreEtiqueta(String etiqueta) {
        return sanearEtiqueta(etiqueta == null ? "etiqueta" : etiqueta);
    }

    private String sanearEtiqueta(String etiqueta) {
        String saneado = etiqueta.replace("::", "_").replace('$', '_')
                .replaceAll("[^A-Za-z0-9_]", "_");
        if (saneado.isEmpty() || Character.isDigit(saneado.charAt(0))) return "L_" + saneado;
        return saneado;
    }

    private int offsetCampo(String tipo, String campo) {
        if (tipo == null || campo == null) return 0;
        Integer offset = offsetsCampos.get(tipo + "$" + campo);
        if (offset != null) return offset;
        int punto = tipo.lastIndexOf('.');
        if (punto >= 0) return offsetsCampos.getOrDefault(tipo.substring(punto + 1) + "$" + campo, 0);
        return 0;
    }

    private String tipoCampo(String tipo, String campo) {
        if (contexto == null || tipo == null || campo == null) return null;
        Tipo encontrado = contexto.tablaTipos().get(tipo);
        if (encontrado == null && tipo.lastIndexOf('.') >= 0) {
            encontrado = contexto.tablaTipos().get(tipo.substring(tipo.lastIndexOf('.') + 1));
        }
        if (encontrado instanceof TipoCompuesto compuesto) {
            Tipo tipoCampo = compuesto.buscarCampo(campo);
            return tipoCampo == null ? null : tipoCampo.getNombre();
        }
        return null;
    }

    private int tamanoTipoCompuesto(String nombreTipo) {
        if (contexto == null || nombreTipo == null) return 1;
        Tipo tipo = contexto.tablaTipos().get(nombreTipo);
        if (tipo == null && nombreTipo.lastIndexOf('.') >= 0) {
            tipo = contexto.tablaTipos().get(nombreTipo.substring(nombreTipo.lastIndexOf('.') + 1));
        }
        if (tipo instanceof TipoCompuesto compuesto) return Math.max(compuesto.nombresCampos().size(), 1);
        return 1;
    }

    private String normalizarTipo(String tipo) {
        if ("float".equals(tipo)) return "double";
        return tipo;
    }

    private boolean esTipoEntero(String tipo) {
        return "int".equals(tipo) || "char".equals(tipo) || "bool".equals(tipo);
    }

    private boolean esMain(String funcion) {
        return funcion != null && ("main".equals(funcion) || funcion.startsWith("main_"));
    }

    private boolean esFuncionPrincipal(String funcion) {
        return funcion == null || esMain(funcion);
    }

    private boolean esLiteralCadena(String operando) {
        return operando != null && operando.length() >= 2
                && operando.startsWith("\"") && operando.endsWith("\"");
    }

    private boolean esLiteralCaracter(String operando) {
        return operando != null && operando.length() >= 2
                && operando.startsWith("'") && operando.endsWith("'");
    }

    private boolean esAccesoArreglo(String operando) {
        return operando != null && operando.indexOf('[') > 0 && operando.endsWith("]");
    }

    private int codigoCaracter(String literal) {
        String valor = decodificar(literal);
        return valor.isEmpty() ? 0 : valor.codePointAt(0);
    }

    private String decodificar(String literal) {
        String contenido = literal.substring(1, literal.length() - 1);
        StringBuilder salida = new StringBuilder();
        for (int i = 0; i < contenido.length(); i++) {
            char actual = contenido.charAt(i);
            if (actual != '\\' || i + 1 >= contenido.length()) {
                salida.append(actual);
                continue;
            }
            char escapado = contenido.charAt(++i);
            switch (escapado) {
                case 'n' -> salida.append('\n');
                case 'r' -> salida.append('\r');
                case 't' -> salida.append('\t');
                case 'b' -> salida.append('\b');
                case 'f' -> salida.append('\f');
                case '0' -> salida.append('\0');
                case '\\' -> salida.append('\\');
                case '"' -> salida.append('"');
                case '\'' -> salida.append('\'');
                case 'u' -> {
                    if (i + 4 < contenido.length()) {
                        try {
                            salida.append((char) Integer.parseInt(contenido.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) {
                            salida.append(escapado);
                        }
                    } else {
                        salida.append(escapado);
                    }
                }
                default -> salida.append(escapado);
            }
        }
        return salida.toString();
    }

    private int nuevaEtiqueta() {
        return ++siguienteEtiqueta;
    }

    private int parseInt(String valor) {
        try {
            return Integer.parseInt(valor == null ? "0" : valor.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}