package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        return generador.resolverVariable("this");
    }
}