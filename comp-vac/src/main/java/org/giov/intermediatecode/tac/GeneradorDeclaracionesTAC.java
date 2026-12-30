package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.frontend.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.frontend.ast.nodos.declaraciones.NodoFuncion;
import org.giov.frontend.ast.nodos.declaraciones.NodoParametro;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.ast.nodos.sentencias.NodoLeer;
import org.giov.frontend.semantic.resolucion.EvaluadorConstantes;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.compuestos.TipoCompuesto;

import java.util.ArrayList;
import java.util.List;

public final class GeneradorDeclaracionesTAC {

    private GeneradorDeclaracionesTAC() {
    }

    public static void generar(GeneradorCuadruplas generador, NodoDeclaracionVar declaracion) {
        generador.verificarNodo(declaracion);
        String variable = generador.declararVariable(declaracion.getNombre());
        Tipo tipoVariable = generador.tipo(declaracion);
        if (tipoVariable instanceof Arreglo arreglo) {
            registrarDimensiones(generador, declaracion, variable, arreglo);
        }

        var inicializador = declaracion.getInicializador();
        if (inicializador instanceof NodoLeer) {
            generador.emitirScan(variable, tipoVariable);
            return;
        }
        if (tipoVariable instanceof Arreglo arreglo && inicializador instanceof NodoInitArreglo init) {
            String valor = generador.generarExpresion(init);
            generador.emitirAsignacion(valor, variable);
            if (generador.tieneDimensionesArreglo(valor)) {
                generador.copiarDimensionesArreglo(valor, variable);
            }
            return;
        }
        if (tipoVariable instanceof Arreglo arreglo
                && inicializador == null && tieneDimensionesReservables(declaracion, arreglo)) {
            reservarArreglo(generador, variable, arreglo);
            return;
        }
        if (inicializador instanceof NodoInitArreglo init) {
            String valor = generador.generarExpresion(init);
            generador.emitirAsignacion(valor, variable);
            return;
        }
        if (inicializador != null) {
            String valor = generador.generarExpresion(inicializador);
            generador.emitirAsignacion(valor, variable);
            if (generador.tieneDimensionesArreglo(valor)) {
                generador.copiarDimensionesArreglo(valor, variable);
            }
        }
    }

    private static boolean tieneDimensionesReservables(NodoDeclaracionVar declaracion, Arreglo arreglo) {
        for (Integer dimension : arreglo.getDimensiones()) {
            if (dimension != null && dimension > 0) return true;
        }
        for (var dimension : declaracion.getDimensiones()) {
            if (dimension != null) return true;
        }
        return false;
    }

    private static void reservarArreglo(GeneradorCuadruplas generador, String variable, Arreglo arreglo) {
        List<String> dimensiones = new ArrayList<>();
        List<String> registradas = generador.dimensionesArreglo(variable);
        if (registradas != null) dimensiones.addAll(registradas);
        List<Integer> dimensionesTipo = arreglo.getDimensiones();
        int cantidad = Math.max(dimensionesTipo.size(), dimensiones.size());
        for (int i = dimensiones.size(); i < cantidad; i++) {
            Integer tamano = i < dimensionesTipo.size() ? dimensionesTipo.get(i) : null;
            dimensiones.add(tamano == null ? "0" : Integer.toString(Math.max(tamano, 0)));
        }
        for (int i = 0; i < dimensiones.size(); i++) {
            if (dimensiones.get(i) == null || dimensiones.get(i).isBlank()) dimensiones.set(i, "0");
        }
        generador.registrarDimensionesArreglo(variable, dimensiones);

        int cabecera = dimensiones.size();
        String total = null;
        for (String dimension : dimensiones) {
            if (total == null) {
                total = dimension;
            } else {
                String producto = generador.nuevoTemporal();
                generador.emitir("*", total, dimension, producto);
                total = producto;
            }
        }
        if (total == null) total = "0";
        String totalConCabecera = generador.nuevoTemporal();
        generador.emitir("+", total, Integer.toString(cabecera), totalConCabecera);

        String base = generador.nuevoTemporal();
        generador.emitir("new", arreglo.getTipoElemento().getNombre(), totalConCabecera, base);
        for (int i = 0; i < dimensiones.size(); i++) {
            generador.emitirAsignacion(dimensiones.get(i), base + "[" + i + "]");
        }
        generador.emitirAsignacion(base, variable);
    }

    private static void registrarDimensiones(GeneradorCuadruplas generador, NodoDeclaracionVar declaracion,
                                             String variable, Arreglo arreglo) {
        List<String> dimensionesOperando = new ArrayList<>();
        List<Integer> tamanos = arreglo.getDimensiones();
        for (int i = 0; i < tamanos.size(); i++) {
            Integer tamano = tamanos.get(i);
            if (tamano != null && tamano > 0) {
                dimensionesOperando.add(Integer.toString(tamano));
                continue;
            }
            if (i < declaracion.getDimensiones().size() && declaracion.getDimensiones().get(i) != null) {
                var expresion = declaracion.getDimensiones().get(i);
                Integer constante = EvaluadorConstantes.entero(expresion);
                if (constante != null) {
                    dimensionesOperando.add(Integer.toString(constante));
                    continue;
                }
                dimensionesOperando.add(generador.generarExpresion(expresion));
            } else {
                dimensionesOperando.add(null);
            }
        }
        generador.registrarDimensionesArreglo(variable, dimensionesOperando);
    }

    public static void generar(GeneradorCuadruplas generador, NodoFuncion funcion) {
        generador.verificarNodo(funcion);
        String firma = generador.firma(funcion.getNombre(), funcion.getParametros());
        String etiquetaFuncion = generador.getClaseActual() == null
                ? firma
                : generador.getClaseActual() + "::" + firma;
        generador.setFuncionActual(etiquetaFuncion);
        generador.emitir("func_begin", etiquetaFuncion, null, null);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            int indiceParametro = 0;
            if (generador.getClaseActual() != null) {
                String thisOperando = generador.declararVariable("this");
                generador.emitir("param_decl", Integer.toString(indiceParametro++), thisOperando, null);
            }
            for (NodoParametro parametro : funcion.getParametros()) {
                if (parametro != null) {
                    String variable = generador.declararVariable(parametro.getNombre());
                    generador.emitir("param_decl", Integer.toString(indiceParametro++), variable, null);
                }
            }
            for (NodoSentencia sentencia : funcion.getBloque()) {
                if (sentencia != null) generador.generarCodigo(sentencia);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        } finally {
            generador.emitir("func_end", etiquetaFuncion, null, null);
            generador.setFuncionActual(null);
        }
    }

    public static void generar(GeneradorCuadruplas generador, NodoEstructuraOClase tipo) {
        generador.verificarNodo(tipo);
        String claseAnterior = generador.getClaseActual();
        TipoCompuesto tipoAnterior = generador.getTipoClaseActual();
        Tipo tipoActual = generador.contexto().tablaTipos().get(tipo.getNombre());
        String etiquetaClase = tipoActual instanceof Clase clase ? clase.getIdentificador() : tipo.getNombre();
        generador.setClaseActual(etiquetaClase);
        generador.setTipoClaseActual(tipoActual instanceof TipoCompuesto compuesto ? compuesto : null);
        try {
            for (NodoFuncion constructor : tipo.getConstructores()) {
                if (constructor != null) generar(generador, constructor);
            }
            for (NodoFuncion metodo : tipo.getMetodos()) {
                if (metodo != null) generar(generador, metodo);
            }
        } finally {
            generador.setClaseActual(claseAnterior);
            generador.setTipoClaseActual(tipoAnterior);
        }
    }
}