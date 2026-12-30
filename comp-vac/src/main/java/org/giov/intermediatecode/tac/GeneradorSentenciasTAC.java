package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.control.NodoMientras;
import org.giov.frontend.ast.nodos.control.NodoPara;
import org.giov.frontend.ast.nodos.control.NodoRamaCaso;
import org.giov.frontend.ast.nodos.control.NodoSeleccion;
import org.giov.frontend.ast.nodos.control.NodoSi;
import org.giov.frontend.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.frontend.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.frontend.ast.nodos.declaraciones.NodoFuncion;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.ast.nodos.sentencias.NodoAsignacion;
import org.giov.frontend.ast.nodos.sentencias.NodoBloque;
import org.giov.frontend.ast.nodos.sentencias.NodoImprimir;
import org.giov.frontend.ast.nodos.sentencias.NodoLeer;
import org.giov.frontend.ast.nodos.sentencias.NodoRetornar;
import org.giov.frontend.ast.nodos.sentencias.NodoRomperContinuar;
import org.giov.frontend.ast.nodos.sentencias.NodoSentenciaExpr;
import org.giov.frontend.types.compuestos.Arreglo;

import java.util.List;
import java.util.Objects;

public final class GeneradorSentenciasTAC {

    private GeneradorSentenciasTAC() {
    }

    public static void generar(GeneradorCuadruplas generador, NodoAST nodo) {
        Objects.requireNonNull(generador);
        Objects.requireNonNull(nodo);
        switch (nodo) {
            case NodoDeclaracionVar declaracion -> GeneradorDeclaracionesTAC.generar(generador, declaracion);
            case NodoEstructuraOClase tipo -> GeneradorDeclaracionesTAC.generar(generador, tipo);
            case NodoFuncion funcion -> GeneradorDeclaracionesTAC.generar(generador, funcion);
            case NodoAsignacion asignacion -> generar(generador, asignacion);
            case NodoBloque bloque -> generar(generador, bloque);
            case NodoImprimir imprimir -> generar(generador, imprimir);
            case NodoRetornar retornar -> generar(generador, retornar);
            case NodoRomperContinuar control -> generar(generador, control);
            case NodoSentenciaExpr expresion -> generar(generador, expresion);
            case NodoSi si -> generar(generador, si);
            case NodoMientras mientras -> generar(generador, mientras);
            case NodoPara para -> generar(generador, para);
            case NodoSeleccion seleccion -> generar(generador, seleccion);
            case NodoRamaCaso caso -> generar(generador, caso);
            default -> generador.nodoNoImplementado(nodo);
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoAsignacion nodo) {
        generador.verificarNodo(nodo);
        String operador = nodo.getOperador() == null ? "=" : nodo.getOperador();
        NodoExpresion destino = nodo.getDestino();
        NodoExpresion valor = nodo.getValor();

        if ("=".equals(operador) && valor instanceof NodoInitArreglo init
                && destino instanceof NodoAcceso acceso
                && acceso.getForma() == NodoAcceso.FormaAcceso.IDENTIFICADOR
                && generador.tipo(destino) instanceof Arreglo arreglo) {
            String base = generador.resolverVariable(acceso.getNombreMiembro());
            generador.inicializarEnArreglo(init, base, arreglo);
            return;
        }

        GeneradorCuadruplas.Lugar lugar = destino instanceof NodoAcceso acceso
                ? generador.generarLugar(acceso)
                : generador.lugarDirecto(generador.generarExpresion(destino));

        if ("=".equals(operador) && valor instanceof NodoLeer) {
            String directo = lugar.directo();
            if (directo != null && !directo.contains("[")) {
                generador.emitirScan(directo, generador.tipo(destino));
            } else {
                String temp = generador.nuevoTemporal();
                generador.emitirScan(temp, generador.tipo(destino));
                lugar.escribir(generador, temp);
            }
            return;
        }

        if ("=".equals(operador)) {
            String valorOperando = generador.generarExpresion(valor);
            lugar.escribir(generador, valorOperando);
            String claveDimensiones = lugar.claveDimensiones();
            if (claveDimensiones != null && generador.tieneDimensionesArreglo(valorOperando)) {
                generador.copiarDimensionesArreglo(valorOperando, claveDimensiones);
            }
            return;
        }

        if (esAsignacionCompuesta(operador)) {
            String actual = lugar.leer(generador);
            String valorOperando = generador.generarExpresion(valor);
            String operacion = operador.substring(0, operador.length() - 1);
            String temp = generador.nuevoTemporal();
            generador.emitirOperacionBinaria(operacion, actual, valorOperando, temp, generador.tipo(nodo));
            lugar.escribir(generador, temp);
        }
    }

    private static boolean esAsignacionCompuesta(String operador) {
        return "+=".equals(operador) || "-=".equals(operador) || "*=".equals(operador)
                || "/=".equals(operador) || "%=".equals(operador);
    }

    private static void generar(GeneradorCuadruplas generador, NodoBloque nodo) {
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            generarLista(generador, nodo.getSentencias());
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoImprimir nodo) {
        generador.verificarNodo(nodo);
        for (NodoExpresion expresion : nodo.getExpresiones()) {
            if (expresion == null) continue;
            generador.emitirPrint(generador.generarExpresion(expresion));
        }
        if (nodo.isSaltoLinea()) generador.emitirSaltoLinea();
    }

    private static void generar(GeneradorCuadruplas generador, NodoRetornar nodo) {
        generador.verificarNodo(nodo);
        if (nodo.getValor() == null) {
            generador.emitir("return", null, null, null);
            return;
        }
        String valor = generador.generarExpresion(nodo.getValor());
        generador.emitir("return", valor, null, null);
    }

    private static void generar(GeneradorCuadruplas generador, NodoRomperContinuar nodo) {
        generador.verificarNodo(nodo);
        String destino = nodo.isRomper()
                ? generador.etiquetaSalidaActual()
                : generador.etiquetaContinuarActual();
        if (destino == null) {
            throw new IllegalStateException("No hay etiqueta destino para "
                    + (nodo.isRomper() ? "romper" : "continuar"));
        }
        generador.emitirSalto(destino);
    }

    private static void generar(GeneradorCuadruplas generador, NodoSentenciaExpr nodo) {
        if (nodo.getExpresion() != null) generador.generarExpresion(nodo.getExpresion());
    }

    private static void generar(GeneradorCuadruplas generador, NodoSi nodo) {
        generador.verificarNodo(nodo);
        String condicion = generador.generarExpresion(nodo.getCondicion());
        List<NodoSentencia> ramaFalsa = nodo.getRamaFalsa();
        if (ramaFalsa.isEmpty()) {
            String fin = generador.nuevaEtiqueta();
            generador.emitirSiFalso(condicion, fin);
            generarBloque(generador, nodo.getRamaVerdadera());
            generador.emitirEtiqueta(fin);
            return;
        }
        String falso = generador.nuevaEtiqueta();
        String fin = generador.nuevaEtiqueta();
        generador.emitirSiFalso(condicion, falso);
        generarBloque(generador, nodo.getRamaVerdadera());
        generador.emitirSalto(fin);
        generador.emitirEtiqueta(falso);
        generarBloque(generador, ramaFalsa);
        generador.emitirEtiqueta(fin);
    }

    private static void generarBloque(GeneradorCuadruplas generador, List<NodoSentencia> sentencias) {
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            generarLista(generador, sentencias);
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoMientras nodo) {
        generador.verificarNodo(nodo);
        String inicio = generador.nuevaEtiqueta();
        String etiquetaCondicion = nodo.isHacerMientras() ? generador.nuevaEtiqueta() : inicio;
        String fin = generador.nuevaEtiqueta();
        generador.apilarSalida(fin);
        generador.apilarContinuar(etiquetaCondicion);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            if (nodo.isHacerMientras()) {
                generador.emitirEtiqueta(inicio);
                generarLista(generador, nodo.getBloque());
                generador.emitirEtiqueta(etiquetaCondicion);
                String condicion = generador.generarExpresion(nodo.getCondicion());
                generador.emitirSiVerdadero(condicion, inicio);
            } else {
                generador.emitirEtiqueta(inicio);
                String condicion = generador.generarExpresion(nodo.getCondicion());
                generador.emitirSiFalso(condicion, fin);
                generarLista(generador, nodo.getBloque());
                generador.emitirSalto(inicio);
            }
            generador.emitirEtiqueta(fin);
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        } finally {
            generador.desapilarContinuar();
            generador.desapilarSalida();
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoPara nodo) {
        generador.verificarNodo(nodo);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            if (nodo.getInicializacion() != null) generador.generarCodigo(nodo.getInicializacion());
            String inicio = generador.nuevaEtiqueta();
            String actualizacion = generador.nuevaEtiqueta();
            String fin = generador.nuevaEtiqueta();
            generador.apilarSalida(fin);
            generador.apilarContinuar(actualizacion);
            try {
                generador.emitirEtiqueta(inicio);
                if (nodo.getCondicion() != null) {
                    String condicion = generador.generarExpresion(nodo.getCondicion());
                    generador.emitirSiFalso(condicion, fin);
                }
                generarLista(generador, nodo.getBloque());
                generador.emitirEtiqueta(actualizacion);
                if (nodo.getActualizacion() != null) generador.generarCodigo(nodo.getActualizacion());
                generador.emitirSalto(inicio);
                generador.emitirEtiqueta(fin);
            } finally {
                generador.desapilarContinuar();
                generador.desapilarSalida();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoSeleccion nodo) {
        generador.verificarNodo(nodo);
        String selector = generador.generarExpresion(nodo.getSelector());
        String fin = generador.nuevaEtiqueta();
        String etiquetaDefault = nodo.getRamaDefault().isEmpty() ? fin : generador.nuevaEtiqueta();
        List<String> etiquetasCasos = new java.util.ArrayList<>(nodo.getCasos().size());

        for (NodoRamaCaso caso : nodo.getCasos()) {
            String etiquetaCaso = generador.nuevaEtiqueta();
            etiquetasCasos.add(etiquetaCaso);
            if (caso != null && caso.getValor() != null) {
                String valorCaso = generador.generarExpresion(caso.getValor());
                String comparacion = generador.nuevoTemporal();
                generador.emitir("==", selector, valorCaso, comparacion);
                generador.emitirSiVerdadero(comparacion, etiquetaCaso);
            }
        }
        generador.emitirSalto(etiquetaDefault);

        generador.apilarSalida(fin);
        try {
            for (int i = 0; i < nodo.getCasos().size(); i++) {
                NodoRamaCaso caso = nodo.getCasos().get(i);
                generador.emitirEtiqueta(etiquetasCasos.get(i));
                if (caso != null) generar(generador, caso);
            }
            if (!nodo.getRamaDefault().isEmpty()) {
                generador.emitirEtiqueta(etiquetaDefault);
                generarBloque(generador, nodo.getRamaDefault());
            }
            generador.emitirEtiqueta(fin);
        } finally {
            generador.desapilarSalida();
        }
    }

    private static void generar(GeneradorCuadruplas generador, NodoRamaCaso nodo) {
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            generarLista(generador, nodo.getBloque());
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }

    private static void generarLista(GeneradorCuadruplas generador, List<? extends NodoAST> nodos) {
        for (NodoAST nodo : nodos) {
            if (nodo != null) generador.generarCodigo(nodo);
        }
    }
}