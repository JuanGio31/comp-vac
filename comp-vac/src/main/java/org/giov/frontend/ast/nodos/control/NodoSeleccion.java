package org.giov.frontend.ast.nodos.control;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoSeleccion extends NodoSentencia {
    private final NodoExpresion selector;
    private final List<NodoRamaCaso> casos;
    private final List<NodoSentencia> ramaDefault;

    public NodoSeleccion(Posicion posicion, NodoExpresion selector, List<NodoRamaCaso> casos,
                         List<NodoSentencia> ramaDefault) {
        super(posicion);
        this.selector = selector;
        this.casos = listaInmutable(casos);
        this.ramaDefault = listaInmutable(ramaDefault);
    }

    public NodoExpresion getSelector() {
        return selector;
    }

    public List<NodoRamaCaso> getCasos() {
        return casos;
    }

    public List<NodoSentencia> getRamaDefault() {
        return ramaDefault;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Las ramas locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoSelector = selector != null ? selector.analizarSemantica(ctx) : ctx.error();
        if (selector != null && tipoSelector != null && !tipoSelector.esError() && !esSelectorValido(tipoSelector)) {
            ctx.reportar(selector, "El selector de selección debe ser int, char, String o bool, pero es "
                    + tipoSelector.getNombre());
        }

        ctx.entrarSeleccion();
        try {
            for (NodoRamaCaso caso : casos) {
                if (caso != null) caso.validar(ctx, tipoSelector);
            }
            analizarEnScope(ctx, "seleccion-default@" + getLinea() + ":" + getColumna(), ramaDefault);
        } finally {
            ctx.salirSeleccion();
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    private boolean esSelectorValido(Tipo tipo) {
        if (tipo == null) return false;
        String nombre = tipo.getNombre();
        return "int".equals(nombre) || "char".equals(nombre)
                || "String".equals(nombre) || "bool".equals(nombre);
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (selector != null) resultado.add(selector);
        resultado.addAll(casos);
        resultado.addAll(ramaDefault);
        return List.copyOf(resultado);
    }

}
