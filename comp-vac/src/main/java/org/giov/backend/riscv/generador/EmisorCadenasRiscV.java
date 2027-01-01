package org.giov.backend.riscv.generador;

import java.nio.charset.StandardCharsets;
import java.util.function.IntSupplier;

/**
 * Emite instrucciones RISC-V para cadenas en heap, concatenación, comparación y formato numérico.
 */
final class EmisorCadenasRiscV {

    private final AnalizadorTiposRiscV tipos;
    private final EmisorMemoriaRiscV memoria;
    private final IntSupplier generadorEtiquetas;
    private StringBuilder cuerpo;
    private boolean usaFormatoNumero;

    EmisorCadenasRiscV(
            AnalizadorTiposRiscV tipos,
            EmisorMemoriaRiscV memoria,
            IntSupplier generadorEtiquetas) {
        this.tipos = tipos;
        this.memoria = memoria;
        this.generadorEtiquetas = generadorEtiquetas;
    }

    /** Configura el cuerpo de salida y si se usará formato numérico. */
    void configurar(StringBuilder cuerpo, boolean usaFormatoNumero) {
        this.cuerpo = cuerpo;
        this.usaFormatoNumero = usaFormatoNumero;
    }

    /** Cambia el buffer donde se emiten las instrucciones. */
    void setCuerpo(StringBuilder cuerpo) {
        this.cuerpo = cuerpo;
    }

    /** Copia un literal de cadena al heap y guarda su puntero. */
    void materializarCadena(String literal, String destino) {
        cuerpo.append("    fcvt.s.w ").append(destino).append(", s1\n");
        for (byte caracter : decodificar(literal).getBytes(StandardCharsets.UTF_8)) {
            cuerpo.append("    li t0, ").append(caracter & 0xff).append('\n')
                    .append("    fcvt.s.w ft5, t0\n");
            memoria.guardarCeldaHeap("s1", "ft5");
            cuerpo.append("    addi s1, s1, 1\n");
        }
        memoria.guardarCeldaHeap("s1", "zero");
        cuerpo.append("    addi s1, s1, 1\n");
    }

    /** Imprime una cadena almacenada en el heap. */
    void emitirPrintHeap(String punteroFloat, int id) {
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

    /** Concatena dos operandos y guarda el resultado en el heap. */
    void emitirConcat(String izquierda, String derecha, String resultado) {
        // Guarda el puntero inicial en la pila para no perderlo si resultado aliasa una entrada.
        memoria.ajustarSp(-16);
        cuerpo.append("    fcvt.s.w ft0, s1\n")
                .append("    fsw ft0, 0(sp)\n");
        emitirAnexarCadena(izquierda);
        emitirAnexarCadena(derecha);
        memoria.guardarCeldaHeap("s1", "zero");
        cuerpo.append("    addi s1, s1, 1\n")
                .append("    flw ft0, 0(sp)\n");
        memoria.guardarDestino(resultado, "ft0");
        memoria.ajustarSp(16);
    }

    /** Compara dos cadenas del heap y guarda el booleano resultante. */
    void emitirIgualdadCadenas(String op, String resultado, String a1, String a2) {
        memoria.cargarOperando(a1, "ft0");
        memoria.cargarOperando(a2, "ft1");
        int id = generadorEtiquetas.getAsInt();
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
        memoria.guardarDestino(resultado, "ft2");
    }

    /** Añade la rutina auxiliar que convierte números a texto en el heap. */
    void emitirRutinaFormatoNumero(StringBuilder ensamblador) {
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

    /** Devuelve el código Unicode del carácter contenido en un literal. */
    static int codigoCaracter(String literal) {
        String valor = decodificar(literal);
        return valor.isEmpty() ? 0 : valor.codePointAt(0);
    }

    /** Añade al heap el contenido de un operando de tipo texto. */
    private void emitirAnexarCadena(String operando) {
        if ("null".equals(operando)) return;
        if (AnalizadorTiposRiscV.esLiteralCadena(operando)) {
            byte[] bytes = decodificar(operando).getBytes(StandardCharsets.UTF_8);
            for (byte caracter : bytes) {
                cuerpo.append("    li t0, ").append(caracter & 0xff).append('\n')
                        .append("    fcvt.s.w ft5, t0\n");
                memoria.guardarCeldaHeap("s1", "ft5");
                cuerpo.append("    addi s1, s1, 1\n");
            }
            return;
        }
        String tipo = tipos.tipoDe(operando);
        if ("String".equals(tipo) || tipo == null && !AnalizadorTiposRiscV.esLiteralCaracter(operando)) {
            memoria.cargarOperando(operando, "ft5");
            int id = generadorEtiquetas.getAsInt();
            String inicio = "__concat_copia_" + id;
            String fin = "__concat_copia_fin_" + id;
            cuerpo.append("    fcvt.w.s t0, ft5, rtz\n")
                    .append(inicio).append(":\n")
                    .append("    slli t1, t0, 2\n    la t2, heap\n    add t2, t2, t1\n")
                    .append("    flw ft6, 0(t2)\n    fcvt.w.s t3, ft6, rtz\n")
                    .append("    beqz t3, ").append(fin).append('\n');
            memoria.guardarCeldaHeap("s1", "ft6");
            cuerpo.append("    addi s1, s1, 1\n    addi t0, t0, 1\n    j ")
                    .append(inicio).append('\n').append(fin).append(":\n");
            return;
        }
        if ("char".equals(tipo) || AnalizadorTiposRiscV.esLiteralCaracter(operando)) {
            memoria.cargarOperando(operando, "ft5");
            memoria.guardarCeldaHeap("s1", "ft5");
            cuerpo.append("    addi s1, s1, 1\n");
            return;
        }
        if (!usaFormatoNumero) {
            throw new IllegalArgumentException("No se puede concatenar el operando TAC: " + operando);
        }
        emitirFormatoNumero(operando);
    }

    /** Convierte un número a texto y lo añade al heap. */
    private void emitirFormatoNumero(String operando) {
        memoria.cargarOperando(operando, "ft5");
        cuerpo.append("    fmv.s fa0, ft5\n")
                .append("    addi sp, sp, -16\n    sw ra, 12(sp)\n")
                .append("    jal ra, __append_float_string\n")
                .append("    lw ra, 12(sp)\n    addi sp, sp, 16\n");
    }

    /** Quita las comillas y procesa las secuencias de escape de un literal. */
    private static String decodificar(String literal) {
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
}
