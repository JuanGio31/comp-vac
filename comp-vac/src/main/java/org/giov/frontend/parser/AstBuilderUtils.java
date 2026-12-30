package org.giov.frontend.parser;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTreeVisitor;
import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoExprBinaria;
import org.giov.frontend.ast.nodos.expresiones.NodoExprUnaria;
import org.giov.util.Lenguaje;
import org.giov.util.Posicion;

import java.util.List;
import java.util.Objects;

/**
 * Utilidades compartidas por los builders de los distintos lenguajes. Reciben
 * contextos y visitantes de ANTLR genéricos para no duplicar la misma lógica
 * en cada ASTBuilder.
 */
public final class AstBuilderUtils {
    private AstBuilderUtils() {
    }

    public static Posicion pos(ParserRuleContext ctx, String archivo, Lenguaje lenguaje) {
        return new Posicion(ctx.getStart().getLine(), ctx.getStart().getCharPositionInLine(),
                archivo, lenguaje);
    }

    public static NodoExprBinaria binaria(Posicion posicion, ParserRuleContext izq, String operador,
                                          ParserRuleContext der, ParseTreeVisitor<NodoAST> visitor) {
        return new NodoExprBinaria(posicion, expresion(izq, visitor), operador, expresion(der, visitor));
    }

    public static NodoExprUnaria unaria(Posicion posicion, String operador, ParserRuleContext operando,
                                        boolean esPostFijo, ParseTreeVisitor<NodoAST> visitor) {
        return new NodoExprUnaria(posicion, operador, expresion(operando, visitor), esPostFijo);
    }

    public static NodoExprUnaria unaria(Posicion posicion, String operador, NodoExpresion operando,
                                        boolean esPostFijo) {
        return new NodoExprUnaria(posicion, operador, operando, esPostFijo);
    }

    public static NodoExpresion expresion(ParserRuleContext ctx, ParseTreeVisitor<NodoAST> visitor) {
        return (NodoExpresion) visitor.visit(ctx);
    }

    public static List<NodoExpresion> expresiones(List<? extends ParserRuleContext> ctxs,
                                                  ParseTreeVisitor<NodoAST> visitor) {
        return ctxs.stream().map(ctx -> expresion(ctx, visitor)).toList();
    }

    public static List<NodoSentencia> sentencias(List<? extends ParserRuleContext> ctxs,
                                                 ParseTreeVisitor<NodoAST> visitor) {
        return ctxs.stream()
                .map(ctx -> (NodoSentencia) visitor.visit(ctx))
                .filter(Objects::nonNull)
                .toList();
    }

    public static NodoAcceso miembro(Posicion posicion, NodoExpresion base, String nombre) {
        return base == null
                ? NodoAcceso.identificador(posicion, nombre)
                : NodoAcceso.miembro(posicion, base, nombre);
    }

    public static NodoAcceso indice(Posicion posicion, NodoExpresion base, NodoExpresion indice) {
        return NodoAcceso.indice(posicion, base, indice);
    }

    public static NodoAcceso llamada(Posicion posicion, NodoExpresion base, List<NodoExpresion> args) {
        if (base instanceof NodoAcceso acceso
                && acceso.getForma() == NodoAcceso.FormaAcceso.IDENTIFICADOR) {
            return NodoAcceso.llamadaGlobal(posicion, acceso.getNombreMiembro(), args);
        }
        return NodoAcceso.llamadaEncadenada(posicion, base, args);
    }
}
