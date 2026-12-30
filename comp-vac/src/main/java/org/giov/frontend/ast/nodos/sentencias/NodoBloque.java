package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoBloque extends NodoSentencia {
    private final List<NodoSentencia> sentencias;

    public NodoBloque(Posicion posicion, List<NodoSentencia> sentencias) {
        super(posicion);
        this.sentencias = listaInmutable(sentencias);
    }

    public List<NodoSentencia> getSentencias() {
        return sentencias;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Los bloques locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        analizarEnScope(ctx, "bloque@" + getLinea() + ":" + getColumna(), hijos());
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(sentencias);
    }
}
