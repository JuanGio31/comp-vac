package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.*;
import org.giov.frontend.ast.nodos.sentencias.NodoLeer;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.Arreglo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GeneradorExpresionesTAC {

    private GeneradorExpresionesTAC() {
    }

    public static String generar(GeneradorCuadruplas generador, NodoExpresion expresion) {
        Objects.requireNonNull(generador);
        Objects.requireNonNull(expresion);
        switch (expresion) {
            case NodoExprBinaria nodo -> {
                return generar(generador, nodo);
            }
            case NodoExprTernaria nodo -> {
                return generar(generador, nodo);
            }
            case NodoExprUnaria nodo -> {
                return generar(generador, nodo);
            }
            case NodoAcceso nodo -> {
                return GeneradorAcceso.generarExpresion(generador, nodo);
            }
            case NodoInitArreglo nodo -> {
                return GeneradorInicializador.generarExpresion(generador, nodo);
            }
            case NodoLiteral nodo -> {
                return generar(generador, nodo);
            }
            case NodoNuevoArreglo nodo -> {
                return generar(generador, nodo);
            }
            case NodoNuevoObjeto nodo -> {
                return generar(generador, nodo);
            }
            case NodoThis nodo -> {
                generador.verificarNodo(nodo);
                return generador.resolverVariable("this");
            }
            case NodoLeer nodo -> {
                generador.verificarNodo(nodo);
                String temp = generador.nuevoTemporal();
                generador.emitirScan(temp, generador.tipo(nodo));
                return temp;
            }
            default -> {
            }
        }
        return generador.expresionNoImplementada(expresion);
    }

    private static String generar(GeneradorCuadruplas generador, NodoExprBinaria nodo) {
        generador.verificarNodo(nodo);
        String opIzq = generador.generarExpresion(nodo.getIzq());
        String opDer = generador.generarExpresion(nodo.getDer());
        String temp = generador.nuevoTemporal();
        generador.emitirOperacionBinaria(nodo.getOperador(), opIzq, opDer, temp,
                generador.tipo(nodo));
        return temp;
    }

    private static String generar(GeneradorCuadruplas generador, NodoExprTernaria nodo) {
        generador.verificarNodo(nodo);
        String cond = generador.generarExpresion(nodo.getCondicion());
        String lFalso = generador.nuevaEtiqueta();
        String lFin = generador.nuevaEtiqueta();
        String temp = generador.nuevoTemporal();

        generador.emitirSiFalso(cond, lFalso);
        generador.emitirAsignacion(generador.generarExpresion(nodo.getExprVerdadera()), temp);
        generador.emitirSalto(lFin);
        generador.emitirEtiqueta(lFalso);
        generador.emitirAsignacion(generador.generarExpresion(nodo.getExprFalsa()), temp);
        generador.emitirEtiqueta(lFin);
        return temp;
    }

    private static String generar(GeneradorCuadruplas generador, NodoExprUnaria nodo) {
        generador.verificarNodo(nodo);
        String operador = nodo.getOperador();
        NodoExpresion operando = nodo.getOperando();
        if (("++".equals(operador) || "--".equals(operador)) && operando instanceof NodoAcceso acceso) {
            GeneradorCuadruplas.Lugar lugar = generador.generarLugar(acceso);
            String actual = lugar.leer(generador);
            String opArit = "++".equals(operador) ? "+" : "-";

            if (nodo.isPostFijo()) {
                String anterior = generador.nuevoTemporal();
                generador.emitirAsignacion(actual, anterior);
                String nuevoValor = generador.nuevoTemporal();
                generador.emitir(opArit, actual, "1", nuevoValor);
                lugar.escribir(generador, nuevoValor);
                return anterior;
            }

            String nuevoValor = generador.nuevoTemporal();
            generador.emitir(opArit, actual, "1", nuevoValor);
            lugar.escribir(generador, nuevoValor);
            return nuevoValor;
        }

        String op = generador.generarExpresion(operando);
        String temp = generador.nuevoTemporal();
        generador.emitir(operador, op, null, temp);
        return temp;
    }

    private static String generar(GeneradorCuadruplas generador, NodoLiteral nodo) {
        generador.verificarNodo(nodo);
        Object valor = nodo.getValor();
        String tipoLiteral = nodo.getTipoLiteral();
        if (valor == null) return "null";
        if ("STRING".equalsIgnoreCase(tipoLiteral)) return "\"" + valor + "\"";
        if ("CHAR".equalsIgnoreCase(tipoLiteral)) return "'" + valor + "'";
        return String.valueOf(valor);
    }

    private static String generar(GeneradorCuadruplas generador, NodoNuevoArreglo nodo) {
        generador.verificarNodo(nodo);
        List<String> dims = new ArrayList<>(nodo.getDimensiones().size());
        for (NodoExpresion dimension : nodo.getDimensiones()) {
            dims.add(dimension == null ? "0" : generador.generarExpresion(dimension));
        }

        String total = dims.isEmpty() ? "0" : dims.getFirst();
        for (int i = 1; i < dims.size(); i++) {
            String producto = generador.nuevoTemporal();
            generador.emitir("*", total, dims.get(i), producto);
            total = producto;
        }
        String totalConCabecera = generador.nuevoTemporal();
        generador.emitir("+", total, Integer.toString(dims.size()), totalConCabecera);

        String temp = generador.nuevoTemporal();
        Tipo tipoArreglo = generador.tipo(nodo);
        String tipoElemento = tipoArreglo instanceof Arreglo arreglo
                ? generador.nombreTipo(arreglo.getTipoElemento())
                : nodo.getTipoElemento();
        generador.emitir("new", tipoElemento, totalConCabecera, temp);
        for (int i = 0; i < dims.size(); i++) {
            generador.emitirAsignacion(dims.get(i), temp + "[" + i + "]");
        }
        generador.registrarDimensionesArreglo(temp, dims);
        return temp;
    }

    private static String generar(GeneradorCuadruplas generador, NodoNuevoObjeto nodo) {
        generador.verificarNodo(nodo);
        String objeto = generador.nuevoTemporal();
        String nombreClase = generador.nombreTipo(generador.tipo(nodo));
        generador.emitir("new", nombreClase, null, objeto);

        var constructor = generador.contexto().getLlamadaResuelta(nodo);
        if (constructor != null) {
            List<String> argsOp = new ArrayList<>();
            argsOp.add(objeto);
            for (NodoExpresion argumento : nodo.getArgs()) {
                argsOp.add(generador.generarExpresion(argumento));
            }
            generador.emitirArgumentos(argsOp);
            generador.emitir("call", generador.nombreFuncion(constructor),
                    Integer.toString(argsOp.size()), null);
        }
        return objeto;
    }

}