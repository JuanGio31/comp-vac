package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.EvaluadorConstantes;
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

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        List<String> dims = new ArrayList<>(dimensiones.size());
        for (NodoExpresion dimension : dimensiones) {
            dims.add(dimension == null ? "0" : dimension.generarExpresion(generador));
        }

        String total = dims.isEmpty() ? "0" : dims.get(0);
        for (int i = 1; i < dims.size(); i++) {
            String producto = generador.nuevoTemporal();
            generador.emitir("*", total, dims.get(i), producto);
            total = producto;
        }
        String totalConCabecera = generador.nuevoTemporal();
        generador.emitir("+", total, Integer.toString(dims.size()), totalConCabecera);

        String temp = generador.nuevoTemporal();
        generador.emitir("new", tipoElemento, totalConCabecera, temp);
        for (int i = 0; i < dims.size(); i++) {
            generador.emitirAsignacion(dims.get(i), temp + "[" + i + "]");
        }
        generador.registrarDimensionesArreglo(temp, dims);
        return temp;
    }
}
