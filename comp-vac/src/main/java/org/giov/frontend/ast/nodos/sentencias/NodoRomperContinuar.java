package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoRomperContinuar extends NodoSentencia {
    private final boolean esRomper;

    public NodoRomperContinuar(Posicion posicion, boolean esRomper) {
        super(posicion);
        this.esRomper = esRomper;
    }

    public boolean isRomper() {
        return esRomper;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (esRomper) {
            if (!ctx.enBucle() && !ctx.enSeleccion()) {
                ctx.reportar(this, "Sentencia romper fuera de un ciclo o selección");
            }
        } else if (!ctx.enBucle()) {
            ctx.reportar(this, "Sentencia continuar fuera de un ciclo");
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }

}
