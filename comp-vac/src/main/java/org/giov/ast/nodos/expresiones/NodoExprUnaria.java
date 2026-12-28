package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        if (("++".equals(operador) || "--".equals(operador))
                && operando instanceof NodoAcceso acceso) {
            GeneradorCuadruplas.Lugar lugar = acceso.generarLugar(generador);
            String actual = lugar.leer(generador);
            String opArit = "++".equals(operador) ? "+" : "-";

            if (esPostFijo) {
                String anterior = generador.nuevoTemporal();
                generador.emitirAsignacion(actual, anterior);
                String nuevoValor = generador.nuevoTemporal();
                generador.emitir(opArit, actual, "1", nuevoValor);
                lugar.escribir(generador, nuevoValor);
                return anterior;
            }

            String nuevoValor = generador.nuevoTemporal();
            generador.emitir(opArit, actual, "1", nuevoValor);
            lugar.escribir(generador, nuevoValor);
            return nuevoValor;
        }

        String op = operando.generarExpresion(generador);
        String temp = generador.nuevoTemporal();
        generador.emitir(operador, op, null, temp);
        return temp;
    }
    
    @Override
    public List<NodoAST> hijos() {
        return List.of(operando);
    }
}
