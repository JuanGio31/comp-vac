package org.giov.ast;

import org.giov.utils.Posicion;

import java.util.List;

public sealed interface NodoExpr extends Nodo {
    record ExprBinaria(Posicion pos, NodoExpr izq, String operador, NodoExpr der) implements NodoExpr {
    }

    record ExprUnaria(Posicion pos, String operador, NodoExpr operando, boolean esPostFijo) implements NodoExpr {
    }

    record ExprTernaria(Posicion pos, NodoExpr condicion, NodoExpr exprVerdadera,
                        NodoExpr exprFalsa) implements NodoExpr {
    }

    record Literal(Posicion pos, Object valor, String tipoLiteral) implements NodoExpr {
    }

    record Acceso(Posicion pos, NodoExpr base, String nombreMiembro, List<NodoExpr> indices,
                  List<NodoExpr> argsLlamada) implements NodoExpr {
    }

    record NuevoObjeto(Posicion pos, String nombreClase, List<NodoExpr> args) implements NodoExpr {
    }

    record NuevoArreglo(Posicion pos, String tipoElemento, List<NodoExpr> dimensiones) implements NodoExpr {
    }

    record InitArreglo(Posicion pos, List<NodoExpr> elementos) implements NodoExpr {
    }

    record Leer(Posicion pos) implements NodoExpr {
    }
}