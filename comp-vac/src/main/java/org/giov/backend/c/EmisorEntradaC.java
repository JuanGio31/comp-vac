package org.giov.backend.c;

import java.util.function.BiConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

final class EmisorEntradaC {

    private final Supplier<StringBuilder> cuerpo;
    private final Supplier<String> nuevoTemporal;
    private final IntSupplier nuevaEtiquetaAux;
    private final BiConsumer<String, String> escribirDestino;
    private final Runnable habilitarScanInt;
    private final Runnable habilitarScanFloat;
    private final Runnable habilitarScanChar;
    private final Runnable habilitarScanTexto;

    EmisorEntradaC(Supplier<StringBuilder> cuerpo,
                   Supplier<String> nuevoTemporal,
                   IntSupplier nuevaEtiquetaAux,
                   BiConsumer<String, String> escribirDestino,
                   Runnable habilitarScanInt,
                   Runnable habilitarScanFloat,
                   Runnable habilitarScanChar,
                   Runnable habilitarScanTexto) {
        this.cuerpo = cuerpo;
        this.nuevoTemporal = nuevoTemporal;
        this.nuevaEtiquetaAux = nuevaEtiquetaAux;
        this.escribirDestino = escribirDestino;
        this.habilitarScanInt = habilitarScanInt;
        this.habilitarScanFloat = habilitarScanFloat;
        this.habilitarScanChar = habilitarScanChar;
        this.habilitarScanTexto = habilitarScanTexto;
    }

    void emitirScan(String op, String destino) {
        StringBuilder salida = cuerpo.get();
        switch (op) {
            case "SCAN_INT" -> {
                habilitarScanInt.run();
                salida.append("    scanf(\"%d\", &scan_int_tmp);\n");
                escribirDestino.accept(destino, "scan_int_tmp");
            }
            case "SCAN_FLOAT", "read" -> {
                habilitarScanFloat.run();
                salida.append("    scanf(\"%f\", &scan_float_tmp);\n");
                escribirDestino.accept(destino, "scan_float_tmp");
            }
            case "SCAN_CHAR" -> {
                habilitarScanChar.run();
                salida.append("    scanf(\" %c\", &scan_char_tmp);\n");
                escribirDestino.accept(destino, "(int)scan_char_tmp");
            }
            case "SCAN_TEXT" -> emitirScanTexto(destino, salida);
            default -> throw new IllegalArgumentException("Escaneo TAC no soportado: " + op);
        }
    }

    private void emitirScanTexto(String destino, StringBuilder salida) {
        habilitarScanTexto.run();
        salida.append("    scanf(\"%4095s\", scan_text_tmp);\n");
        String inicio = nuevoTemporal.get();
        String indice = nuevoTemporal.get();
        String caracter = nuevoTemporal.get();
        int id = nuevaEtiquetaAux.getAsInt();
        String loop = "SCAN_TEXTO_INICIO_" + id;
        String fin = "SCAN_TEXTO_FIN_" + id;
        salida.append("    ").append(inicio).append(" = H;\n");
        salida.append("    ").append(indice).append(" = 0;\n");
        salida.append("    ").append(loop).append(":;\n");
        salida.append("    ").append(caracter).append(" = scan_text_tmp[(int)")
                .append(indice).append("];\n");
        salida.append("    if (").append(caracter).append(" == 0) goto ").append(fin).append(";\n");
        salida.append("    heap[(int)H] = ").append(caracter).append(";\n");
        salida.append("    H = H + 1;\n");
        salida.append("    ").append(indice).append(" = ").append(indice).append(" + 1;\n");
        salida.append("    goto ").append(loop).append(";\n");
        salida.append("    ").append(fin).append(":;\n");
        salida.append("    heap[(int)H] = 0;\n");
        salida.append("    H = H + 1;\n");
        escribirDestino.accept(destino, inicio);
    }
}