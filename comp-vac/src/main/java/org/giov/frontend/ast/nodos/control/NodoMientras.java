package org.giov.frontend.ast.nodos.control;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.ScopeSemantico;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoMientras extends NodoSentencia {
    private final NodoExpresion condicion;
    private final List<NodoSentencia> bloque;
    private final boolean esHacerMientras;

    public NodoMientras(Posicion posicion, NodoExpresion condicion, List<NodoSentencia> bloque,
                        boolean esHacerMientras) {
        super(posicion);
        this.condicion = condicion;
        this.bloque = listaInmutable(bloque);
        this.esHacerMientras = esHacerMientras;
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    public boolean isHacerMientras() {
        return esHacerMientras;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // El cuerpo del bucle se analiza en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        try (ScopeSemantico scope = ctx.abrirScope(
                "mientras@" + getLinea() + ":" + getColumna())) {
            if (condicion != null) {
                Tipo tipoCondicion = condicion.analizarSemantica(ctx);
                ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion,
                        esHacerMientras ? "hacer-mientras" : "mientras");
            }
            ctx.entrarBucle();
            try {
                analizarLista(ctx, bloque);
            } finally {
                ctx.salirBucle();
            }
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (condicion != null) resultado.add(condicion);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }

}
