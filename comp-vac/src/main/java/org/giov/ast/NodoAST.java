package org.giov.ast;

import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class NodoAST {
    private final Posicion posicion;

    protected NodoAST(Posicion posicion) {
        this.posicion = posicion;
    }

    public void recolectar(ColeccionContext ctx) {
        for (NodoAST hijo : hijos()) {
            hijo.recolectar(ctx);
        }
    }

    /**
     * Analiza semánticamente cada nodo no nulo de la lista dada.
     */
    protected static void analizarLista(ColeccionContext ctx, List<? extends NodoAST> nodos) {
        if (nodos == null) return;
        for (NodoAST nodo : nodos) {
            if (nodo != null) nodo.analizarSemantica(ctx);
        }
    }

    /**
     * Analiza semánticamente cada nodo de {@code nodos} dentro de un scope nuevo.
     */
    protected static void analizarEnScope(ColeccionContext ctx, String nombre,
                                          List<? extends NodoAST> nodos) {
        ctx.tablaSimbolos().entrarScope(nombre);
        try {
            analizarLista(ctx, nodos);
        } finally {
            ctx.tablaSimbolos().salirScope();
        }
    }

    /**
     * Registra el tipo inferido para este nodo en el contexto y lo devuelve.
     */
    protected final Tipo registrarTipo(ColeccionContext ctx, Tipo tipo) {
        Tipo resultado = tipo == null ? ctx.error() : tipo;
        ctx.registrarTipo(this, resultado);
        return resultado;
    }

    public abstract Tipo analizarSemantica(ColeccionContext ctx);

    /**
     * Devuelve los nodos hijos directos de este nodo en el orden de sus campos.
     * La lista es inmutable y no contiene elementos nulos
     */
    public abstract List<NodoAST> hijos();

    public int getLinea() {
        return posicion.linea();
    }

    public int getColumna() {
        return posicion.columna();
    }

    public Posicion pos() {
        return posicion;
    }

    /**
     * Devuelve una copia inmutable de la lista. Si la lista es {@code null} se
     * devuelve una lista vacía inmutable, de modo que los nodos nunca expongan
     * una lista {@code null}. Se conservan los elementos {@code null} que la
     * lista original pudiera contener (p. ej. dimensiones sin tamaño).
     */
    protected static <T> List<T> listaInmutable(List<T> lista) {
        return lista == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(lista));
    }
}