package org.giov.backend.c;

import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class EmisorCadenasC {

    private final Supplier<StringBuilder> cuerpo;
    private final Supplier<String> nuevoTemporal;
    private final IntSupplier nuevaEtiquetaAux;
    private final Function<String, String> operand;
    private final Function<String, String> tipoDe;
    private final Predicate<String> esCadena;
    private final BiConsumer<String, String> escribirDestino;
    private final Runnable habilitarBufferNumero;

    EmisorCadenasC(Supplier<StringBuilder> cuerpo,
                   Supplier<String> nuevoTemporal,
                   IntSupplier nuevaEtiquetaAux,
                   Function<String, String> operand,
                   Function<String, String> tipoDe,
                   Predicate<String> esCadena,
                   BiConsumer<String, String> escribirDestino,
                   Runnable habilitarBufferNumero) {
        this.cuerpo = cuerpo;
        this.nuevoTemporal = nuevoTemporal;
        this.nuevaEtiquetaAux = nuevaEtiquetaAux;
        this.operand = operand;
        this.tipoDe = tipoDe;
        this.esCadena = esCadena;
        this.escribirDestino = escribirDestino;
        this.habilitarBufferNumero = habilitarBufferNumero;
    }

    void emitirIgualdadCadenas(String op, String a1, String a2, String resultado) {
        String p1 = operandoComoCadena(a1);
        String p2 = operandoComoCadena(a2);
        String i1 = nuevoTemporal.get();
        String i2 = nuevoTemporal.get();
        String c1 = nuevoTemporal.get();
        String c2 = nuevoTemporal.get();
        String salida = nuevoTemporal.get();
        int id = nuevaEtiquetaAux.getAsInt();
        String inicio = "IGUAL_CADENA_INICIO_" + id;
        String diferente = "IGUAL_CADENA_DIF_" + id;
        String fin = "IGUAL_CADENA_FIN_" + id;
        boolean negar = "!=".equals(op);

        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(i1).append(" = ").append(p1).append(";\n");
        salidaC.append("    ").append(i2).append(" = ").append(p2).append(";\n");
        salidaC.append("    ").append(salida).append(" = ").append(negar ? 0 : 1).append(";\n");
        salidaC.append("    ").append(inicio).append(":;\n");
        salidaC.append("    ").append(c1).append(" = heap[(int)").append(i1).append("];\n");
        salidaC.append("    ").append(c2).append(" = heap[(int)").append(i2).append("];\n");
        salidaC.append("    if (").append(c1).append(" != ").append(c2)
                .append(") goto ").append(diferente).append(";\n");
        salidaC.append("    if (").append(c1).append(" == 0) goto ").append(fin).append(";\n");
        salidaC.append("    ").append(i1).append(" = ").append(i1).append(" + 1;\n");
        salidaC.append("    ").append(i2).append(" = ").append(i2).append(" + 1;\n");
        salidaC.append("    goto ").append(inicio).append(";\n");
        salidaC.append("    ").append(diferente).append(":;\n");
        salidaC.append("    ").append(salida).append(" = ").append(negar ? 1 : 0).append(";\n");
        salidaC.append("    ").append(fin).append(":;\n");
        escribirDestino.accept(resultado, salida);
    }

    void emitirPrintCadena(String inicio) {
        String indice = nuevoTemporal.get();
        String caracter = nuevoTemporal.get();
        int etiqueta = nuevaEtiquetaAux.getAsInt();
        String etiquetaInicio = "CADENA_INICIO_" + etiqueta;
        String etiquetaFin = "CADENA_FIN_" + etiqueta;
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(indice).append(" = ").append(inicio).append(";\n");
        salidaC.append("    ").append(etiquetaInicio).append(":;\n");
        salidaC.append("    ").append(caracter).append(" = heap[(int)").append(indice).append("];\n");
        salidaC.append("    if (").append(caracter).append(" == 0) goto ").append(etiquetaFin).append(";\n");
        salidaC.append("    printf(\"%c\", (int)").append(caracter).append(");\n");
        salidaC.append("    ").append(indice).append(" = ").append(indice).append(" + 1;\n");
        salidaC.append("    goto ").append(etiquetaInicio).append(";\n");
        salidaC.append("    ").append(etiquetaFin).append(":;\n");
    }

    void emitirConcat(String a1, String a2, String resultado) {
        String izquierdo = operandoComoCadena(a1);
        String derecho = operandoComoCadena(a2);
        String inicio = nuevoTemporal.get();
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(inicio).append(" = H;\n");
        copiarCadenaAlHeap(izquierdo, "CONCAT");
        copiarCadenaAlHeap(derecho, "CONCAT");
        salidaC.append("    heap[(int)H] = 0;\n");
        salidaC.append("    H = H + 1;\n");
        escribirDestino.accept(resultado, inicio);
    }

    String operandoComoCadena(String valor) {
        if ("null".equals(valor)) return operand.apply(valor);
        if (LiteralesC.esCadenaLiteral(valor)) return materializarCadena(valor);
        String tipo = tipoDe.apply(valor);
        if (LiteralesC.esCaracterLiteral(valor) || "char".equals(tipo)) {
            return materializarCaracter(operand.apply(valor));
        }
        if (esCadena.test(valor) || tipo == null || "?".equals(tipo)) {
            return operand.apply(valor);
        }
        return materializarNumero(operand.apply(valor));
    }

    String materializarCadena(String literal) {
        byte[] caracteres = LiteralesC.decodificar(literal).getBytes(StandardCharsets.UTF_8);
        String inicio = nuevoTemporal.get();
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(inicio).append(" = H;\n");
        for (byte caracter : caracteres) {
            salidaC.append("    heap[(int)H] = ").append(caracter & 0xff).append(";\n");
            salidaC.append("    H = H + 1;\n");
        }
        salidaC.append("    heap[(int)H] = 0;\n");
        salidaC.append("    H = H + 1;\n");
        return inicio;
    }

    private String materializarCaracter(String valor) {
        String inicio = nuevoTemporal.get();
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(inicio).append(" = H;\n");
        salidaC.append("    heap[(int)H] = (int)").append(valor).append(";\n");
        salidaC.append("    H = H + 1;\n");
        salidaC.append("    heap[(int)H] = 0;\n");
        salidaC.append("    H = H + 1;\n");
        return inicio;
    }

    private String materializarNumero(String valor) {
        habilitarBufferNumero.run();
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    sprintf(buffer_numero_tmp, \"%g\", (float)").append(valor).append(");\n");
        String inicio = nuevoTemporal.get();
        String indice = nuevoTemporal.get();
        String caracter = nuevoTemporal.get();
        int id = nuevaEtiquetaAux.getAsInt();
        String loop = "NUMERO_INICIO_" + id;
        String fin = "NUMERO_FIN_" + id;
        salidaC.append("    ").append(inicio).append(" = H;\n");
        salidaC.append("    ").append(indice).append(" = 0;\n");
        salidaC.append("    ").append(loop).append(":;\n");
        salidaC.append("    ").append(caracter).append(" = buffer_numero_tmp[(int)")
                .append(indice).append("];\n");
        salidaC.append("    if (").append(caracter).append(" == 0) goto ").append(fin).append(";\n");
        salidaC.append("    heap[(int)H] = ").append(caracter).append(";\n");
        salidaC.append("    H = H + 1;\n");
        salidaC.append("    ").append(indice).append(" = ").append(indice).append(" + 1;\n");
        salidaC.append("    goto ").append(loop).append(";\n");
        salidaC.append("    ").append(fin).append(":;\n");
        salidaC.append("    heap[(int)H] = 0;\n");
        salidaC.append("    H = H + 1;\n");
        return inicio;
    }

    private void copiarCadenaAlHeap(String inicioCadena, String prefijo) {
        String indice = nuevoTemporal.get();
        String caracter = nuevoTemporal.get();
        int id = nuevaEtiquetaAux.getAsInt();
        String loop = prefijo + "_INICIO_" + id;
        String fin = prefijo + "_FIN_" + id;
        StringBuilder salidaC = cuerpo.get();
        salidaC.append("    ").append(indice).append(" = ").append(inicioCadena).append(";\n");
        salidaC.append("    ").append(loop).append(":;\n");
        salidaC.append("    ").append(caracter).append(" = heap[(int)").append(indice).append("];\n");
        salidaC.append("    if (").append(caracter).append(" == 0) goto ").append(fin).append(";\n");
        salidaC.append("    heap[(int)H] = ").append(caracter).append(";\n");
        salidaC.append("    H = H + 1;\n");
        salidaC.append("    ").append(indice).append(" = ").append(indice).append(" + 1;\n");
        salidaC.append("    goto ").append(loop).append(";\n");
        salidaC.append("    ").append(fin).append(":;\n");
    }
}