package org.giov.ast;


import org.giov.utils.Posicion;

import java.util.List;

public sealed interface NodoSentencia extends Nodo {
    record EstructuraOClase(Posicion pos, String nombre, boolean esClase, List<DeclaracionVar> atributos,
                            List<Funcion> constructores, List<Funcion> metodos) implements NodoSentencia {
    }

    record DeclaracionVar(Posicion pos, String tipo, String nombre, List<NodoExpr> dimensiones,
                          NodoExpr inicializador) implements NodoSentencia {
    }

    record Asignacion(Posicion pos, NodoExpr destino, String operador, NodoExpr valor) implements NodoSentencia {
    }

    record Si(Posicion pos, NodoExpr condicion, List<NodoSentencia> ramaVerdadera,
              List<NodoSentencia> ramaFalsa) implements NodoSentencia {
    }

    record Seleccion(Posicion pos, NodoExpr selector, List<RamaCaso> casos,
                     List<NodoSentencia> ramaDefault) implements NodoSentencia {
        public record RamaCaso(Posicion pos, NodoExpr valor, List<NodoSentencia> bloque) {
        }
    }

    record Mientras(Posicion pos, NodoExpr condicion, List<NodoSentencia> bloque,
                    boolean esHacerMientras) implements NodoSentencia {
    }

    record Para(Posicion pos, NodoSentencia inicializacion, NodoExpr condicion, NodoSentencia actualizacion,
                List<NodoSentencia> bloque) implements NodoSentencia {
    }

    record Retornar(Posicion pos, NodoExpr valor) implements NodoSentencia {
    }

    record RomperContinuar(Posicion pos, boolean esRomper) implements NodoSentencia {
    }

    record Imprimir(Posicion pos, List<NodoExpr> expresiones, boolean saltoLinea) implements NodoSentencia {
    }

    record SentenciaExpr(Posicion pos, NodoExpr expresion) implements NodoSentencia {
    }

}
