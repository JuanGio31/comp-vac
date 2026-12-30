package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoExprBinaria extends NodoExpresion {
    private final NodoExpresion izq;
    private final String operador;
    private final NodoExpresion der;

    public NodoExprBinaria(Posicion posicion, NodoExpresion izq, String operador, NodoExpresion der) {
        super(posicion);
        this.izq = izq;
        this.operador = operador;
        this.der = der;
    }

    public NodoExpresion getIzq() {
        return izq;
    }

    public String getOperador() {
        return operador;
    }

    public NodoExpresion getDer() {
        return der;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoIzq = izq.analizarSemantica(ctx);
        Tipo tipoDer = der.analizarSemantica(ctx);

        Tipo resultado = ctx.comprobadorTipos()
                .tipoOperacionBinaria(this, operador, tipoIzq, tipoDer);
        return registrarTipo(ctx, resultado);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of(izq, der);
    }
}
