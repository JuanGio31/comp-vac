package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.resolucion.ResolutorInicializador;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoInitArreglo extends NodoExpresion {
    private final List<NodoExpresion> elementos;

    public NodoInitArreglo(Posicion posicion, List<NodoExpresion> elementos) {
        super(posicion);
        this.elementos = listaInmutable(elementos);
    }

    public List<NodoExpresion> getElementos() {
        return elementos;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return ResolutorInicializador.analizar(ctx, this);
    }

    public Tipo validarContra(ColeccionContext ctx, Tipo tipoEsperado) {
        return ResolutorInicializador.validarContra(ctx, this, tipoEsperado);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(elementos);
    }

}
