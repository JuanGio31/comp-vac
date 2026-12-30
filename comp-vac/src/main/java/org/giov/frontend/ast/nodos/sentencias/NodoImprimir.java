package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoImprimir extends NodoSentencia {
    private final List<NodoExpresion> expresiones;
    private final boolean saltoLinea;

    public NodoImprimir(Posicion posicion, List<NodoExpresion> expresiones, boolean saltoLinea) {
        super(posicion);
        this.expresiones = listaInmutable(expresiones);
        this.saltoLinea = saltoLinea;
    }

    public List<NodoExpresion> getExpresiones() {
        return expresiones;
    }

    public boolean isSaltoLinea() {
        return saltoLinea;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        for (NodoExpresion expresion : expresiones) {
            if (expresion == null) continue;
            Tipo tipo = expresion.analizarSemantica(ctx);
            if (tipo != null && !tipo.esError() && tipo.esVoid()) {
                ctx.reportar(expresion, "No se puede imprimir una expresión de tipo void");
            }
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(expresiones);
    }

}
