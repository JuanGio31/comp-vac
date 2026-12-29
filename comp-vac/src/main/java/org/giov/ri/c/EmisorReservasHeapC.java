package org.giov.ri.c;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class EmisorReservasHeapC {

    private final Supplier<StringBuilder> cuerpo;
    private final Function<String, String> operand;
    private final BiConsumer<String, String> escribirDestino;
    private final Function<String, Integer> tamanoObjeto;
    private final Map<Integer, String> argumentos;

    EmisorReservasHeapC(Supplier<StringBuilder> cuerpo,
                        Function<String, String> operand,
                        BiConsumer<String, String> escribirDestino,
                        Function<String, Integer> tamanoObjeto,
                        Map<Integer, String> argumentos) {
        this.cuerpo = cuerpo;
        this.operand = operand;
        this.escribirDestino = escribirDestino;
        this.tamanoObjeto = tamanoObjeto;
        this.argumentos = argumentos;
    }

    void emitirNuevo(String resultado, String tipo, String tamanoExpresion) {
        System.out.println(tipo);
        if (tamanoExpresion != null) {
            String tamano = operand.apply(tamanoExpresion);
            escribirDestino.accept(resultado, "H");
            cuerpo.get().append("    H = H + (").append(tamano).append(");\n");
        } else {
            escribirDestino.accept(resultado, "H");
            cuerpo.get().append("    H = H + (").append(tamanoObjeto.apply(tipo)).append(");\n");
        }
        argumentos.clear();
    }

    void emitirNuevoArreglo(String resultado, String cantidadDimensiones) {
        int cantidad = parseInt(cantidadDimensiones);
        List<String> dimensiones = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            dimensiones.add(argumentos.getOrDefault(i, "0"));
        }
        String tamano = dimensiones.isEmpty() ? "0" : String.join(" * ", dimensiones);
        escribirDestino.accept(resultado, "H");
        cuerpo.get().append("    H = H + (").append(tamano).append(");\n");
        argumentos.clear();
    }

    void emitirNuevoArregloInicializado(String resultado, String tamanoExpresion) {
        String tamano = tamanoExpresion == null ? "0" : tamanoExpresion;
        escribirDestino.accept(resultado, "H");
        cuerpo.get().append("    H = H + (").append(tamano).append(");\n");
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}