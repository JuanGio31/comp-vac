package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String opIzq = izq.generarExpresion(generador);
        String opDer = der.generarExpresion(generador);
        String temp = generador.nuevoTemporal();
        generador.emitirOperacionBinaria(operador, opIzq, opDer, temp, generador.tipo(this));
        return temp;
    }


    @Override
    public List<NodoAST> hijos() {
        return List.of(izq, der);
    }
}
