package org.giov.ast;

import org.giov.ast.NodoSentencia.EstructuraOClase;
import org.giov.ast.NodoSentencia.DeclaracionVar;
import org.giov.utils.Posicion;

import java.util.List;

public sealed interface Nodo permits Nodo.Funcion, Nodo.Importacion, Nodo.Parametro, Nodo.Programa, NodoExpr, NodoSentencia {
    Posicion pos();

    record Programa(Posicion pos, String lenguajeOrigen, List<Importacion> imports,
                    List<EstructuraOClase> tipos, List<DeclaracionVar> variablesGlobales,
                    List<Funcion> funciones) implements Nodo {
    }

    record Importacion(Posicion pos, String path) implements Nodo {
    }

    record Parametro(Posicion pos, String tipo, String nombre, boolean esReferencia) implements Nodo {
    }

    record Funcion(Posicion pos, String nombre, String tipoReturn, List<Parametro> parametros,
                   List<NodoSentencia> bloque) implements Nodo {
    }
}