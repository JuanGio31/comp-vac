package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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
