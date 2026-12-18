package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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
            if (dimension instanceof NodoLiteral literal
                    && literal.getValor() instanceof Number numero) {
                tamanos.add(numero.intValue());
            } else {
                tamanos.add(0);
            }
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
