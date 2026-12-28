package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        if (valor == null) {
            generador.emitir("return", null, null, null);
            return;
        }
        String val = valor.generarExpresion(generador);
        generador.emitir("return", val, null, null);
    }
}
