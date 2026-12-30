package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.resolucion.EvaluadorConstantes;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoNuevoArreglo extends NodoExpresion {
    private final String tipoElemento;
    private final List<NodoExpresion> dimensiones;

    public NodoNuevoArreglo(Posicion posicion, String tipoElemento, List<NodoExpresion> dimensiones) {
        super(posicion);
        this.tipoElemento = tipoElemento;
        this.dimensiones = listaInmutable(dimensiones);
    }

    public String getTipoElemento() {
        return tipoElemento;
    }

    public List<NodoExpresion> getDimensiones() {
        return dimensiones;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoBase = ctx.resolverTipo(this, tipoElemento);
        List<Integer> tamanos = new ArrayList<>(dimensiones.size());
        for (NodoExpresion dimension : dimensiones) {
            if (dimension == null) {
                tamanos.add(0);
                continue;
            }
            Tipo tipoDimension = dimension.analizarSemantica(ctx);
            ctx.comprobadorTipos().validarAsignacion(dimension, ctx.getTipo("int"), tipoDimension,
                    "tamaño de nuevo arreglo");
            Integer constante = EvaluadorConstantes.entero(dimension);
            tamanos.add(constante == null ? 0 : constante);
        }

        if (tipoBase == null || tipoBase.esError()) {
            return registrarTipo(ctx, ctx.error());
        }
        if (tamanos.isEmpty()) {
            ctx.reportar(this, "Un arreglo nuevo debe tener al menos una dimensión");
            return registrarTipo(ctx, ctx.error());
        }
        return registrarTipo(ctx, ctx.registrarArreglo(tipoBase, tamanos));
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        for (NodoExpresion dimension : dimensiones) {
            if (dimension != null) resultado.add(dimension);
        }
        return List.copyOf(resultado);
    }

}
