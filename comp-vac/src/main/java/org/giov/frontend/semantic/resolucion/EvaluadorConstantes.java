package org.giov.frontend.semantic.resolucion;

import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoExprBinaria;
import org.giov.frontend.ast.nodos.expresiones.NodoExprUnaria;
import org.giov.frontend.ast.nodos.expresiones.NodoLiteral;

/**
 * Calcula el valor entero de una expresión constante sencilla del AST:
 * literales enteros, operadores unarios y operaciones binarias básicas.
 */
public final class EvaluadorConstantes {
    private EvaluadorConstantes() {
    }

    public static Integer entero(NodoExpresion expresion) {
        if (expresion instanceof NodoLiteral literal) {
            return literal.getValor() instanceof Integer valor ? valor : null;
        }
        if (expresion instanceof NodoExprUnaria unaria) {
            return evaluarUnaria(unaria);
        }
        if (expresion instanceof NodoExprBinaria binaria) {
            return evaluarBinaria(binaria);
        }
        return null;
    }

    private static Integer evaluarUnaria(NodoExprUnaria unaria) {
        Integer valor = entero(unaria.getOperando());
        if (valor == null || unaria.getOperador() == null) return null;
        return switch (unaria.getOperador()) {
            case "-" -> -valor;
            case "+" -> valor;
            default -> null;
        };
    }

    private static Integer evaluarBinaria(NodoExprBinaria binaria) {
        Integer izquierda = entero(binaria.getIzq());
        Integer derecha = entero(binaria.getDer());
        if (izquierda == null || derecha == null || binaria.getOperador() == null) return null;
        return switch (binaria.getOperador()) {
            case "+" -> izquierda + derecha;
            case "-" -> izquierda - derecha;
            case "*" -> izquierda * derecha;
            case "/" -> derecha == 0 ? null : izquierda / derecha;
            case "%" -> derecha == 0 ? null : izquierda % derecha;
            default -> null;
        };
    }
}
