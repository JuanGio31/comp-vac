package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoSentenciaExpr extends NodoSentencia {
    private final NodoExpresion expresion;

    public NodoSentenciaExpr(Posicion posicion, NodoExpresion expresion) {
        super(posicion);
        this.expresion = expresion;
    }

    public NodoExpresion getExpresion() {
        return expresion;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (expresion == null) return registrarTipo(ctx, ctx.voidType());
        return registrarTipo(ctx, expresion.analizarSemantica(ctx));
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of(expresion);
    }
}
