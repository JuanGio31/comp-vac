package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoLeer extends NodoExpresion {
    public NodoLeer(Posicion posicion) {
        super(posicion);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return registrarTipo(ctx, ctx.getTipo("String"));
    }

}
