package org.giov.frontend.ast.nodos.sentencias;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoAsignacion extends NodoSentencia {
    private final NodoExpresion destino;
    private final String operador;
    private final NodoExpresion valor;

    public NodoAsignacion(Posicion posicion, NodoExpresion destino, String operador, NodoExpresion valor) {
        super(posicion);
        this.destino = destino;
        this.operador = operador;
        this.valor = valor;
    }

    public NodoExpresion getDestino() {
        return destino;
    }

    public String getOperador() {
        return operador;
    }

    public NodoExpresion getValor() {
        return valor;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (destino == null || valor == null) {
            ctx.reportar(this, "Asignación incompleta");
            return registrarTipo(ctx, ctx.error());
        }

        Tipo tipoDestino = destino.analizarSemantica(ctx);
        if (tipoDestino != null && !tipoDestino.esError()
                && (!(destino instanceof NodoAcceso acceso) || !acceso.esDestinoAsignable(ctx))) {
            ctx.reportar(destino, "El destino de la asignación no es asignable");
        }

        Tipo tipoValor = valor.analizarSemantica(ctx);
        String op = operador == null ? "=" : operador;

        if (tipoDestino != null && !tipoDestino.esError() && tipoValor != null && !tipoValor.esError()) {
            if ("=".equals(op)) {
                if (!(valor instanceof NodoLeer && tipoDestino.esPrimitivo())) {
                    ctx.comprobadorTipos().validarAsignacion(this, tipoDestino, tipoValor,
                            "asignación a variable o miembro");
                }
            } else if (esAsignacionCompuesta(op)) {
                String operacion = op.substring(0, op.length() - 1);
                Tipo tipoResultado = ctx.comprobadorTipos()
                        .tipoOperacionCompuesta(this, operacion, tipoDestino, tipoValor);
                if (tipoResultado != null && !tipoResultado.esError()) {
                    ctx.comprobadorTipos().validarAsignacion(this, tipoDestino, tipoResultado,
                            "asignación compuesta '" + op + "'");
                }
            } else {
                ctx.reportar(this, "Operador de asignación no soportado: " + op);
            }
        }

        return registrarTipo(ctx, tipoDestino);
    }

    private boolean esAsignacionCompuesta(String op) {
        return "+=".equals(op) || "-=".equals(op) || "*=".equals(op)
                || "/=".equals(op) || "%=".equals(op);
    }


    @Override
    public List<NodoAST> hijos() {
        return List.of(destino, valor);
    }

}
