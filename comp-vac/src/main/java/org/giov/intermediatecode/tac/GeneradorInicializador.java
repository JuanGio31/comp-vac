package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.compuestos.Estructura;
import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.List;

/**
 * Genera el código de tres direcciones de los inicializadores de arreglos y
 * estructuras.
 */
public final class GeneradorInicializador {

    private GeneradorInicializador() {
    }

    public static String generarExpresion(GeneradorCuadruplas generador, NodoInitArreglo nodo) {
        generador.verificarNodo(nodo);
        Tipo tipo = generador.tipo(nodo);
        if (tipo instanceof Estructura estructura) {
            return generarEstructura(generador, nodo, estructura);
        }
        if (tipo instanceof Arreglo arreglo) {
            List<NodoExpresion> elementos = nodo.getElementos();
            List<Integer> dimensiones = dimensionesEfectivas(arreglo, elementos);
            int total = 1;
            for (int dimension : dimensiones) total *= Math.max(dimension, 1);
            int cabecera = dimensiones.size();
            String totalConCabecera = generador.nuevoTemporal();
            generador.emitir("+", Integer.toString(total), Integer.toString(cabecera),
                    totalConCabecera);
            String base = generador.nuevoTemporal();
            generador.emitir("new", generador.nombreTipo(arreglo.getTipoElemento()),
                    totalConCabecera, base);
            registrarCabecera(generador, base, dimensiones);
            registrarDimensiones(generador, base, dimensiones);
            inicializarNivel(generador, base, arreglo, elementos, dimensiones, 0, 0);
            return base;
        }
        throw new IllegalStateException("Inicializador con tipo no soportado: " + tipo.getNombre());
    }

    /**
     * Escribe los elementos de un inicializador directamente sobre la base
     * aplanada del arreglo destino, usando asignaciones clásicas base[offset].
     */
    public static void inicializarEnArreglo(GeneradorCuadruplas generador, NodoInitArreglo nodo,
                                            String base, Arreglo arreglo) {
        List<NodoExpresion> elementos = nodo.getElementos();
        List<Integer> dimensiones = dimensionesEfectivas(arreglo, elementos);
        registrarCabecera(generador, base, dimensiones);
        registrarDimensiones(generador, base, dimensiones);
        inicializarNivel(generador, base, arreglo, elementos, dimensiones, 0, 0);
    }

    private static void registrarCabecera(GeneradorCuadruplas generador, String base,
                                          List<Integer> dimensiones) {
        for (int i = 0; i < dimensiones.size(); i++) {
            String tamano = Integer.toString(Math.max(dimensiones.get(i), 1));
            generador.emitirAsignacion(tamano, base + "[" + i + "]");
        }
    }

    private static void registrarDimensiones(GeneradorCuadruplas generador, String base,
                                             List<Integer> dimensiones) {
        List<String> dimensionesOp = new ArrayList<>();
        for (int dimension : dimensiones) {
            dimensionesOp.add(Integer.toString(dimension));
        }
        generador.registrarDimensionesArreglo(base, dimensionesOp);
    }

    private static List<Integer> dimensionesEfectivas(Arreglo arreglo,
                                                      List<NodoExpresion> elementos) {
        List<Integer> dimensiones = new ArrayList<>(arreglo.getDimensiones());
        if (dimensiones.isEmpty()) {
            dimensiones.add(elementos.size());
            return dimensiones;
        }
        for (int i = 0; i < dimensiones.size(); i++) {
            if (dimensiones.get(i) == null || dimensiones.get(i) <= 0) {
                dimensiones.set(i, tamanoNivel(elementos, i));
            }
        }
        return dimensiones;
    }

    private static int tamanoNivel(List<NodoExpresion> elementos, int nivel) {
        List<NodoExpresion> actuales = elementos;
        for (int i = 0; i < nivel && actuales != null && !actuales.isEmpty(); i++) {
            NodoExpresion primero = actuales.getFirst();
            actuales = primero instanceof NodoInitArreglo sub ? sub.getElementos() : null;
        }
        return actuales == null ? 1 : Math.max(actuales.size(), 1);
    }

    private static void inicializarNivel(GeneradorCuadruplas generador, String base,
                                         Arreglo arreglo, List<NodoExpresion> actuales,
                                         List<Integer> dimensiones, int nivel, int offsetBase) {
        int stride = 1;
        for (int i = nivel + 1; i < dimensiones.size(); i++) {
            stride *= Math.max(dimensiones.get(i), 1);
        }
        boolean ultimoNivel = nivel >= dimensiones.size() - 1;
        int cabecera = dimensiones.size();
        for (int i = 0; i < actuales.size(); i++) {
            NodoExpresion elemento = actuales.get(i);
            if (elemento == null) continue;
            int offset = offsetBase + i * stride;
            if (!ultimoNivel && elemento instanceof NodoInitArreglo sub) {
                inicializarNivel(generador, base, arreglo, sub.getElementos(),
                        dimensiones, nivel + 1, offset);
                continue;
            }
            if (!ultimoNivel) {
                // Forma inesperada: se trata como valor en el desplazamiento calculado.
                String valor = generador.generarExpresion(elemento);
                generador.emitir("=", valor, null, base + "[" + (offset + cabecera) + "]");
                continue;
            }
            if (elemento instanceof NodoInitArreglo sub
                    && arreglo.getTipoElemento() instanceof Estructura) {
                String valor = generador.generarExpresion(sub);
                generador.emitir("=", valor, null, base + "[" + (offset + cabecera) + "]");
                continue;
            }
            String valor = generador.generarExpresion(elemento);
            generador.emitir("=", valor, null, base + "[" + (offset + cabecera) + "]");
        }
    }

    private static String generarEstructura(GeneradorCuadruplas generador, NodoInitArreglo nodo,
                                            Estructura estructura) {
        String temp = generador.nuevoTemporal();
        generador.emitir("new", generador.nombreTipo(estructura), null, temp);
        List<String> campos = new ArrayList<>(estructura.nombresCampos());
        List<NodoExpresion> elementos = nodo.getElementos();
        int total = Math.min(campos.size(), elementos.size());
        for (int i = 0; i < total; i++) {
            String campo = campos.get(i);
            NodoExpresion elemento = elementos.get(i);
            if (elemento == null) continue;
            String dir = generador.nuevoTemporal();
            generador.emitir("field_addr", temp, campo, dir);
            Tipo tipoCampo = estructura.buscarCampo(campo);
            if (elemento instanceof NodoInitArreglo sub
                    && tipoCampo instanceof Arreglo) {
                String arreglo = generador.generarExpresion(sub);
                generador.emitir("store", arreglo, null, dir);
                continue;
            }
            String valor = generador.generarExpresion(elemento);
            generador.emitir("store", valor, null, dir);
        }
        return temp;
    }
}
