package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoRetornar extends NodoSentencia {
    private final NodoExpresion valor;

    public NodoRetornar(Posicion posicion, NodoExpresion valor) {
        super(posicion);
        this.valor = valor;
    }

    public NodoExpresion getValor() {
        return valor;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo esperado = ctx.retornoActual();
        if (esperado == null) {
            ctx.reportar(this, "Sentencia retornar fuera de una función");
            if (valor != null) valor.analizarSemantica(ctx);
            return registrarTipo(ctx, ctx.error());
        }

        if (valor == null) {
            if (!esperado.esError() && !esperado.esVoid()) {
                ctx.reportar(this, "La función debe retornar un valor de tipo " + esperado.getNombre());
            }
            return registrarTipo(ctx, ctx.voidType());
        }

        Tipo tipoValor = valor.analizarSemantica(ctx);
        if (esperado.esVoid()) {
            if (tipoValor != null && !tipoValor.esError()) {
                ctx.reportar(this, "Una función void no puede retornar un valor");
            }
        } else {
            ctx.comprobadorTipos().validarAsignacion(this, esperado, tipoValor, "retorno");
        }
        return registrarTipo(ctx, ctx.voidType());
    }
    
    @Override
    public List<NodoAST> hijos() {
        if (valor == null) return List.of();
        return List.of(valor);
    }

}
