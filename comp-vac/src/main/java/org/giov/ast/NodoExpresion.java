package org.giov.ast;

import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.utils.Posicion;

public abstract class NodoExpresion extends NodoAST {
    protected NodoExpresion(Posicion posicion) {
        super(posicion);
    }

    public String generarExpresion(GeneradorCuadruplas generador) {
        return generador.expresionNoImplementada(this);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generarExpresion(generador);
    }
}