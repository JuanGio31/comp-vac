package org.giov.backend.c;

import org.giov.backend.memoria.GeneradorStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

final class EmisorLlamadasC {

    private final Supplier<StringBuilder> cuerpo;
    private final GeneradorStack stack;
    private final Map<Integer, String> argumentos;
    private final Map<String, String> nombresFunciones;
    private final BiFunction<String, Integer, String> resolverFuncion;
    private final Function<String, String> nombreC;
    private final Function<String, String> operand;
    private final Predicate<String> esMain;
    private final Supplier<String> nuevoDirTemp;
    private final Supplier<String> nuevoTemporal;
    private final BiConsumer<String, String> escribirDestino;
    private final Map<String, List<Integer>> retornos = new LinkedHashMap<>();
    private int siguienteRetorno;

    EmisorLlamadasC(Supplier<StringBuilder> cuerpo,
                    GeneradorStack stack,
                    Map<Integer, String> argumentos,
                    Map<String, String> nombresFunciones,
                    BiFunction<String, Integer, String> resolverFuncion,
                    Function<String, String> nombreC,
                    Function<String, String> operand,
                    Predicate<String> esMain,
                    Supplier<String> nuevoDirTemp,
                    Supplier<String> nuevoTemporal,
                    BiConsumer<String, String> escribirDestino) {
        this.cuerpo = cuerpo;
        this.stack = stack;
        this.argumentos = argumentos;
        this.nombresFunciones = nombresFunciones;
        this.resolverFuncion = resolverFuncion;
        this.nombreC = nombreC;
        this.operand = operand;
        this.esMain = esMain;
        this.nuevoDirTemp = nuevoDirTemp;
        this.nuevoTemporal = nuevoTemporal;
        this.escribirDestino = escribirDestino;
    }

    void reiniciar() {
        siguienteRetorno = 0;
        retornos.clear();
    }

    void emitirArgumento(String indice, String valorArgumento) {
        String valor = nuevoDirTemp.get();
        String expresion = operand.apply(valorArgumento);
        cuerpo.get().append("    ").append(valor).append(" = ").append(expresion).append(";\n");
        argumentos.put(parseInt(indice), valor);
    }

    void emitirLlamada(String funcion, String resultado, String cantidadArgumentos, String fn) {
        int cantidad = Math.max(parseInt(cantidadArgumentos), 0);
        String funcionResuelta = resolverFuncion.apply(funcion, cantidad);
        if (funcionResuelta == null) funcionResuelta = funcion == null ? "funcion" : funcion;
        List<Integer> parametros = stack.offsetsParametros(funcionResuelta);
        if (parametros.size() < cantidad) {
            String prefijo = funcionResuelta + "$";
            parametros = stack.getOffsets().entrySet().stream()
                    .filter(entrada -> entrada.getKey().startsWith(prefijo))
                    .map(Map.Entry::getValue)
                    .sorted()
                    .limit(cantidad)
                    .toList();
        }
        int tamanoMarco = stack.tamanioMarco(fn);
        int idRetorno = ++siguienteRetorno;
        StringBuilder salida = cuerpo.get();
        String base = nuevoDirTemp.get();
        salida.append("    ").append(base).append(" = P + ").append(tamanoMarco).append(";\n");
        for (int i = 0; i < cantidad && i < parametros.size(); i++) {
            String valor = argumentos.getOrDefault(i, "0");
            salida.append("    stack[(int)(").append(base).append(" + ")
                    .append(parametros.get(i)).append(")] = ").append(valor).append(";\n");
        }
        salida.append("    stack[(int)(").append(base).append(" + 1)] = ")
                .append(idRetorno).append(";\n");
        salida.append("    P = ").append(base).append(";\n");
        String etiquetaC = nombresFunciones.getOrDefault(funcionResuelta, nombreC.apply(funcionResuelta));
        salida.append("    goto ").append(etiquetaC).append(";\n");
        salida.append("R").append(idRetorno).append(":;\n");
        if (resultado != null) {
            String valorRetorno = nuevoTemporal.get();
            salida.append("    ").append(valorRetorno).append(" = stack[(int)P];\n");
            salida.append("    P = P - ").append(tamanoMarco).append(";\n");
            escribirDestino.accept(resultado, valorRetorno);
        } else {
            salida.append("    P = P - ").append(tamanoMarco).append(";\n");
        }
        retornos.computeIfAbsent(funcionResuelta, ignorado -> new ArrayList<>()).add(idRetorno);
        argumentos.clear();
    }

    void emitirFinFuncion(String funcion) {
        StringBuilder salida = cuerpo.get();
        salida.append("    ").append(nombreC.apply(funcion)).append("_fin:;\n");
        String idRetorno = nuevoTemporal.get();
        salida.append("    ").append(idRetorno).append(" = stack[(int)(P + 1)];\n");
        for (int id : retornos.getOrDefault(funcion, List.of())) {
            salida.append("    if (").append(idRetorno).append(" == ").append(id)
                    .append(") goto R").append(id).append(";\n");
        }
        salida.append("    goto FIN;\n");
    }

    void emitirReturn(String valor, String fn) {
        String expresion = valor == null ? "0" : operand.apply(valor);
        StringBuilder salida = cuerpo.get();
        if (fn == null || esMain.test(fn)) {
            salida.append("    goto FIN;\n");
        } else {
            salida.append("    stack[(int)P] = ").append(expresion).append(";\n");
            salida.append("    goto ").append(nombreC.apply(fn)).append("_fin;\n");
        }
    }

    private int parseInt(String valor) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}