package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoExprUnaria extends NodoExpresion {
    private final String operador;
    private final NodoExpresion operando;
    private final boolean esPostFijo;

    public NodoExprUnaria(Posicion posicion, String operador, NodoExpresion operando, boolean esPostFijo) {
        super(posicion);
        this.operador = operador;
        this.operando = operando;
        this.esPostFijo = esPostFijo;
    }

    public String getOperador() {
        return operador;
    }

    public NodoExpresion getOperando() {
        return operando;
    }

    public boolean isPostFijo() {
        return esPostFijo;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoOperando = operando.analizarSemantica(ctx);
        Tipo resultado = ctx.comprobadorTipos().tipoOperacionUnaria(this, operador, tipoOperando);
        String op = operador == null ? "" : operador;
        if (("++".equals(op) || "--".equals(op)) && resultado != null && !resultado.esError()
                && (!(operando instanceof NodoAcceso acceso) || !acceso.esDestinoAsignable(ctx))) {
            ctx.reportar(operando, "El operando de '" + op + "' debe ser asignable");
            resultado = ctx.error();
        }
        return registrarTipo(ctx, resultado);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of(operando);
    }
}
