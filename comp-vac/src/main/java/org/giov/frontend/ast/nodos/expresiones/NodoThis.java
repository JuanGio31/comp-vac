package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoThis extends NodoExpresion {
    public NodoThis(Posicion posicion) {
        super(posicion);
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (ctx.claseActual() == null) {
            ctx.reportar(this, "this solo puede usarse dentro de una clase");
            return registrarTipo(ctx, ctx.error());
        }
        return registrarTipo(ctx, ctx.claseActual());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }

}