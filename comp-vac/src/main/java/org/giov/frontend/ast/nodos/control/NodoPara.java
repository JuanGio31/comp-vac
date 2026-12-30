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

public class NodoPara extends NodoSentencia {
    private final NodoSentencia inicializacion;
    private final NodoExpresion condicion;
    private final NodoSentencia actualizacion;
    private final List<NodoSentencia> bloque;

    public NodoPara(Posicion posicion, NodoSentencia inicializacion, NodoExpresion condicion,
                    NodoSentencia actualizacion, List<NodoSentencia> bloque) {
        super(posicion);
        this.inicializacion = inicializacion;
        this.condicion = condicion;
        this.actualizacion = actualizacion;
        this.bloque = listaInmutable(bloque);
    }

    public NodoSentencia getInicializacion() {
        return inicializacion;
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public NodoSentencia getActualizacion() {
        return actualizacion;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // El cuerpo del bucle se analiza en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        try (ScopeSemantico scope = ctx.abrirScope(
                "para@" + getLinea() + ":" + getColumna())) {
            if (inicializacion != null) inicializacion.analizarSemantica(ctx);
            if (condicion != null) {
                Tipo tipoCondicion = condicion.analizarSemantica(ctx);
                ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion, "para");
            }
            ctx.entrarBucle();
            try {
                if (actualizacion != null) actualizacion.analizarSemantica(ctx);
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
        if (inicializacion != null) resultado.add(inicializacion);
        if (condicion != null) resultado.add(condicion);
        if (actualizacion != null) resultado.add(actualizacion);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }

}
