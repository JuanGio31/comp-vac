package org.giov.backend.riscv.generador;

import org.giov.backend.memoria.GeneradorStack;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;

import java.util.*;

/**
 * Genera ensamblador RV32F para RARS a partir de las cuádruplas TAC.
 */
public final class GeneradorRiscV {

    private static final int TAMANO_MEMORIA_CELDAS = 100_000;

    private final List<Cuadrupla> cuadruplas;
    private final GeneradorStack stack;
    private final AnalizadorTiposRiscV tipos;
    private final EmisorMemoriaRiscV memoria;
    private final EmisorCadenasRiscV cadenas;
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
        this.stack = new GeneradorStack(this.cuadruplas);
        this.tipos = new AnalizadorTiposRiscV(this.cuadruplas, contexto);
        this.memoria = new EmisorMemoriaRiscV(this.stack, this.tipos.temporalesMain());
        this.cadenas = new EmisorCadenasRiscV(this.tipos, this.memoria, this::nuevaEtiqueta);
        this.memoria.setEmisorCadenas(this.cadenas);
    }

    /** Traduce las cuádruplas a un programa ensamblador RISC-V completo. */
    public String traducir() {
        reiniciarEstado();
        emitirDatos();
        actualizarContextoEmision(principal, null);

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
                .append("    li s1, 1\n")
                .append("    j __programa_principal\n");
        for (StringBuilder funcion : funciones.values()) ensamblador.append(funcion);
        ensamblador.append("__programa_principal:\n").append(principal)
                .append("    li a7, 10\n")
                .append("    ecall\n");
        cadenas.emitirRutinaFormatoNumero(ensamblador);
        return ensamblador.toString();
    }

    /** Limpia los buffers y detecta si se necesitan rutinas de texto o formato. */
    private void reiniciarEstado() {
        datos.setLength(0);
        principal.setLength(0);
        funciones.clear();
        argumentos.clear();
        dentroDeFuncion = false;
        siguienteEtiqueta = 0;
        usaTextoEntrada = cuadruplas.stream().anyMatch(c -> "SCAN_TEXT".equals(c.op()));
        usaFormatoNumero = cuadruplas.stream().anyMatch(c -> "concat".equals(c.op()));
        cadenas.configurar(principal, usaFormatoNumero);
        actualizarContextoEmision(principal, null);
    }

    /** Redirige la emisión al cuerpo de la función actual. */
    private void actualizarContextoEmision(StringBuilder nuevoCuerpo, String nuevaFuncion) {
        cuerpo = nuevoCuerpo;
        funcionActual = nuevaFuncion;
        memoria.setContextoEmision(nuevoCuerpo, nuevaFuncion);
        cadenas.setCuerpo(nuevoCuerpo);
    }

    /** Declara stack, heap, buffers y temporales globales en la sección de datos. */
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
        for (String etiqueta : tipos.temporalesMain().values()) {
            datos.append(etiqueta).append(": .word 0\n");
        }
    }

    /** Abre el bloque de una función o del programa principal. */
    private void iniciarFuncion(String nombre) {
        dentroDeFuncion = true;
        argumentos.clear();
        if (AnalizadorTiposRiscV.esMain(nombre)) {
            actualizarContextoEmision(principal, nombre);
            return;
        }
        String etiqueta = tipos.etiquetasFuncion().computeIfAbsent(nombre, AnalizadorTiposRiscV::nombreEtiquetaFuncion);
        StringBuilder cuerpoFuncion = funciones.computeIfAbsent(nombre, ignorado -> new StringBuilder());
        actualizarContextoEmision(cuerpoFuncion, nombre);
        cuerpo.append(etiqueta).append(":\n")
                .append("    addi sp, sp, -16\n")
                .append("    sw ra, 12(sp)\n");
    }

    /** Cierra la función actual y restaura la emisión del programa principal. */
    private void terminarFuncion() {
        if (funcionActual != null && !AnalizadorTiposRiscV.esMain(funcionActual)) {
            memoria.emitirStoreStackOffset(0, "zero");
            cuerpo.append(AnalizadorTiposRiscV.etiquetaFinFuncion(funcionActual)).append(":\n")
                    .append("    lw ra, 12(sp)\n")
                    .append("    addi sp, sp, 16\n")
                    .append("    ret\n");
        }
        dentroDeFuncion = false;
        argumentos.clear();
        actualizarContextoEmision(principal, null);
    }

    /** Traduce una cuádrupla TAC a instrucciones RISC-V. */
    private void emitir(Cuadrupla cuadrupla) {
        String op = cuadrupla.op();
        String a1 = cuadrupla.arg1();
        String a2 = cuadrupla.arg2();
        String resultado = cuadrupla.resultado();
        switch (op) {
            case "label" -> cuerpo.append(AnalizadorTiposRiscV.nombreEtiqueta(resultado)).append(":\n");
            case "goto" -> cuerpo.append("    j ").append(AnalizadorTiposRiscV.nombreEtiqueta(resultado)).append('\n');
            case "ifTrue", "ifFalse" -> emitirRama(op, a1, resultado);
            case "=" -> {
                memoria.cargarOperando(a1, "ft0");
                memoria.guardarDestino(resultado, "ft0");
            }
            case "+", "-", "*", "/", "%", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                    emitirOperacion(op, resultado, a1, a2);
            case "!" -> emitirNegacion(resultado, a1);
            case "print" -> emitirPrint(a1);
            case "println" -> emitirSaltoDeLinea();
            case "concat" -> cadenas.emitirConcat(a1, a2, resultado);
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

    /** Emite operaciones aritméticas, lógicas y comparaciones. */
    private void emitirOperacion(String op, String resultado, String a1, String a2) {
        if (("+".equals(op) || "-".equals(op)) && a2 == null) {
            memoria.cargarOperando(a1, "ft0");
            if ("-".equals(op)) cuerpo.append("    fneg.s ft0, ft0\n");
            memoria.guardarDestino(resultado, "ft0");
            return;
        }
        if (("==".equals(op) || "===".equals(op) || "!=".equals(op))
                && ("String".equals(tipos.tipoDe(a1)) || "String".equals(tipos.tipoDe(a2)))) {
            cadenas.emitirIgualdadCadenas(op, resultado, a1, a2);
            return;
        }
        memoria.cargarOperando(a1, "ft0");
        memoria.cargarOperando(a2, "ft1");
        switch (op) {
            case "+" -> cuerpo.append("    fadd.s ft2, ft0, ft1\n");
            case "-" -> cuerpo.append("    fsub.s ft2, ft0, ft1\n");
            case "*" -> cuerpo.append("    fmul.s ft2, ft0, ft1\n");
            case "/" -> {
                if (AnalizadorTiposRiscV.esTipoEntero(tipos.tipoDe(a1))
                        && AnalizadorTiposRiscV.esTipoEntero(tipos.tipoDe(a2))) {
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
        memoria.guardarDestino(resultado, "ft2");
    }

    /** Emite la negación lógica de un operando. */
    private void emitirNegacion(String resultado, String operando) {
        memoria.cargarOperando(operando, "ft0");
        cuerpo.append("    fmv.w.x ft1, zero\n")
                .append("    feq.s t0, ft0, ft1\n")
                .append("    fcvt.s.w ft2, t0\n");
        memoria.guardarDestino(resultado, "ft2");
    }

    /** Emite un salto condicional para ifTrue o ifFalse. */
    private void emitirRama(String op, String condicion, String destino) {
        memoria.cargarOperando(condicion, "ft0");
        cuerpo.append("    fmv.w.x ft1, zero\n")
                .append("    feq.s t0, ft0, ft1\n")
                .append("    b").append("ifFalse".equals(op) ? "nez" : "eqz")
                .append(" t0, ").append(AnalizadorTiposRiscV.nombreEtiqueta(destino)).append('\n');
    }

    /** Imprime un valor según su tipo. */
    private void emitirPrint(String operando) {
        if (operando == null || "SALTO".equals(operando)) {
            emitirSaltoDeLinea();
            return;
        }
        String tipo = tipos.tipoDe(operando);
        if (AnalizadorTiposRiscV.esLiteralCadena(operando) || "String".equals(tipo)) {
            if (AnalizadorTiposRiscV.esLiteralCadena(operando)) {
                int id = nuevaEtiqueta();
                cadenas.materializarCadena(operando, "ft0");
                cadenas.emitirPrintHeap("ft0", id);
            } else {
                memoria.cargarOperando(operando, "ft0");
                cadenas.emitirPrintHeap("ft0", nuevaEtiqueta());
            }
        } else if ("bool".equals(tipo)) {
            memoria.cargarOperando(operando, "ft0");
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
        } else if ("char".equals(tipo) || AnalizadorTiposRiscV.esLiteralCaracter(operando)) {
            memoria.cargarOperando(operando, "ft0");
            cuerpo.append("    fcvt.w.s a0, ft0, rtz\n    li a7, 11\n    ecall\n");
        } else if ("double".equals(tipo)) {
            memoria.cargarOperando(operando, "ft0");
            cuerpo.append("    fmv.s fa0, ft0\n    li a7, 2\n    ecall\n");
        } else {
            memoria.cargarOperando(operando, "ft0");
            cuerpo.append("    fcvt.w.s a0, ft0, rtz\n    li a7, 1\n    ecall\n");
        }
    }

    /** Imprime un salto de línea. */
    private void emitirSaltoDeLinea() {
        cuerpo.append("    li a0, 10\n")
                .append("    li a7, 11\n    ecall\n");
    }

    /** Reserva espacio en el heap para un objeto o arreglo. */
    private void emitirNuevo(String resultado, String tipo, String tamano) {
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        memoria.guardarDestino(resultado, "ft0");
        if (tamano != null) {
            memoria.cargarOperando(tamano, "ft0");
            cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    add s1, s1, t0\n");
        } else {
            int cantidad = tipos.tamanoTipoCompuesto(tipo);
            cuerpo.append("    addi s1, s1, ").append(cantidad).append('\n');
        }
        argumentos.clear();
    }

    /** Reserva un arreglo vacío usando las dimensiones indicadas en los argumentos. */
    private void emitirNuevoArreglo(String resultado, String cantidadDimensiones) {
        int cantidad = Math.max(parseInt(cantidadDimensiones), 0);
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        memoria.guardarDestino(resultado, "ft0");
        cuerpo.append("    li t0, ").append(cantidad == 0 ? 0 : 1).append('\n');
        for (int i = 0; i < cantidad; i++) {
            memoria.cargarOperando(argumentos.getOrDefault(i, "0"), "ft5");
            cuerpo.append("    fcvt.w.s t1, ft5, rtz\n    mul t0, t0, t1\n");
        }
        cuerpo.append("    add s1, s1, t0\n");
        argumentos.clear();
    }

    /** Reserva un arreglo inicializado con el tamaño indicado. */
    private void emitirNuevoArregloInicializado(String resultado, String tamano) {
        cuerpo.append("    fcvt.s.w ft0, s1\n");
        memoria.guardarDestino(resultado, "ft0");
        memoria.cargarOperando(tamano == null ? "0" : tamano, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    add s1, s1, t0\n");
    }

    /** Calcula la dirección de un elemento de arreglo en el heap. */
    private void emitirDireccionIndice(String resultado, String base, String indice) {
        memoria.calcularIndiceHeap(base, indice);
        cuerpo.append("    fcvt.s.w ft0, t2\n");
        memoria.guardarDestino(resultado, "ft0");
    }

    /** Carga un elemento de arreglo desde el heap. */
    private void emitirCargaIndice(String resultado, String base, String indice) {
        memoria.calcularIndiceHeap(base, indice);
        memoria.cargarCeldaHeap("t2", "ft0");
        memoria.guardarDestino(resultado, "ft0");
    }

    /** Calcula la dirección de un campo dentro de un objeto. */
    private void emitirDireccionCampo(String resultado, String base, String campo) {
        memoria.cargarOperando(base, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    li t1, ")
                .append(tipos.offsetCampo(tipos.tipoDe(base), campo)).append("\n    add t0, t0, t1\n")
                .append("    fcvt.s.w ft0, t0\n");
        memoria.guardarDestino(resultado, "ft0");
    }

    /** Carga el valor de un campo de un objeto. */
    private void emitirCargaCampo(String resultado, String base, String campo) {
        memoria.cargarOperando(base, "ft0");
        cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    li t1, ")
                .append(tipos.offsetCampo(tipos.tipoDe(base), campo)).append("\n    add t0, t0, t1\n");
        memoria.cargarCeldaHeap("t0", "ft0");
        memoria.guardarDestino(resultado, "ft0");
    }

    /** Almacena un valor en una dirección de memoria. */
    private void emitirStore(String direccion, String valor) {
        memoria.cargarOperando(valor, "ft0");
        memoria.cargarOperando(direccion, "ft5");
        cuerpo.append("    fcvt.w.s t0, ft5, rtz\n");
        memoria.guardarCeldaHeap("t0", "ft0");
    }

    /** Prepara los argumentos, invoca una función y recupera su resultado. */
    private void emitirLlamada(String funcion, String resultado, String cantidadArgumentos) {
        String resuelta = tipos.resolverFuncion(funcion);
        int cantidad = Math.max(parseInt(cantidadArgumentos), argumentos.isEmpty() ? 0 : argumentos.lastKey() + 1);
        int bytesTemporal = ((cantidad * 4 + 15) / 16) * 16;
        memoria.ajustarSp(-bytesTemporal);
        for (int i = 0; i < cantidad; i++) {
            memoria.cargarOperando(argumentos.getOrDefault(i, "0"), "ft0");
            cuerpo.append("    fsw ft0, ").append(i * 4).append("(sp)\n");
        }
        int tamanoMarco = stack.tamanioMarco(funcionActual);
        memoria.ajustarP(tamanoMarco);
        List<Integer> offsets = stack.offsetsParametros(resuelta);
        for (int i = 0; i < cantidad; i++) {
            int offset = i < offsets.size() ? offsets.get(i) : 2 + i;
            cuerpo.append("    flw ft0, ").append(i * 4).append("(sp)\n");
            memoria.emitirStoreStackOffset(offset, "ft0");
        }
        cuerpo.append("    jal ra, ").append(tipos.etiquetasFuncion().getOrDefault(resuelta,
                AnalizadorTiposRiscV.nombreEtiquetaFuncion(resuelta))).append('\n');
        memoria.ajustarP(-tamanoMarco);
        if (resultado != null) {
            if (tamanoMarco >= -2048 && tamanoMarco <= 2047) {
                cuerpo.append("    addi t0, s0, ").append(tamanoMarco).append('\n');
            } else {
                cuerpo.append("    li t0, ").append(tamanoMarco).append("\n    add t0, s0, t0\n");
            }
            cuerpo.append("    slli t0, t0, 2\n    la t1, stack\n    add t0, t0, t1\n")
                    .append("    flw ft0, 0(t0)\n");
            memoria.guardarDestino(resultado, "ft0");
        }
        memoria.ajustarSp(bytesTemporal);
        argumentos.clear();
    }

    /** Devuelve un valor de la función o finaliza el programa principal. */
    private void emitirRetorno(String valor) {
        if (valor == null) {
            cuerpo.append("    fmv.w.x ft0, zero\n");
        } else {
            memoria.cargarOperando(valor, "ft0");
        }
        if (funcionActual == null || AnalizadorTiposRiscV.esMain(funcionActual)) {
            cuerpo.append("    li a7, 10\n    ecall\n");
        } else {
            memoria.emitirStoreStackOffset(0, "ft0");
            cuerpo.append("    j ").append(AnalizadorTiposRiscV.etiquetaFinFuncion(funcionActual)).append('\n');
        }
    }

    /** Convierte un valor al tipo indicado por la cuádrupla. */
    private void emitirConversion(String resultado, String valor, String tipo) {
        memoria.cargarOperando(valor, "ft0");
        if (AnalizadorTiposRiscV.esTipoEntero(AnalizadorTiposRiscV.normalizarTipo(tipo))) {
            cuerpo.append("    fcvt.w.s t0, ft0, rtz\n    fcvt.s.w ft0, t0\n");
        }
        memoria.guardarDestino(resultado, "ft0");
    }

    /** Lee un valor de la entrada según la operación TAC. */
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
                memoria.guardarDestino(destino, "ft0");
                cuerpo.append("    la t0, __buffer_entrada\n")
                        .append(inicio).append(":\n    lbu t1, 0(t0)\n")
                        .append("    beqz t1, ").append(fin).append('\n')
                        .append("    li t2, 10\n    beq t1, t2, ").append(fin).append('\n')
                        .append("    fcvt.s.w ft5, t1\n");
                memoria.guardarCeldaHeap("s1", "ft5");
                cuerpo.append("    addi s1, s1, 1\n    addi t0, t0, 1\n    j ")
                        .append(inicio).append('\n').append(fin).append(":\n");
                memoria.guardarCeldaHeap("s1", "zero");
                cuerpo.append("    addi s1, s1, 1\n");
            }
            default -> throw new IllegalArgumentException("Lectura TAC no soportada: " + op);
        }
        if (!"SCAN_TEXT".equals(op)) memoria.guardarDestino(destino, "ft0");
    }

    /** Genera un identificador único para etiquetas locales. */
    private int nuevaEtiqueta() {
        return ++siguienteEtiqueta;
    }

    /** Convierte un operando numérico a entero, usando 0 si no es válido. */
    private static int parseInt(String valor) {
        try {
            return Integer.parseInt(valor == null ? "0" : valor.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
