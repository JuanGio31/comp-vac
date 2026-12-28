package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoImprimir extends NodoSentencia {
    private final List<NodoExpresion> expresiones;
    private final boolean saltoLinea;

    public NodoImprimir(Posicion posicion, List<NodoExpresion> expresiones, boolean saltoLinea) {
        super(posicion);
        this.expresiones = listaInmutable(expresiones);
        this.saltoLinea = saltoLinea;
    }

    public List<NodoExpresion> getExpresiones() {
        return expresiones;
    }

    public boolean isSaltoLinea() {
        return saltoLinea;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        for (NodoExpresion expresion : expresiones) {
            if (expresion == null) continue;
            Tipo tipo = expresion.analizarSemantica(ctx);
            if (tipo != null && !tipo.esError() && tipo.esVoid()) {
                ctx.reportar(expresion, "No se puede imprimir una expresión de tipo void");
            }
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(expresiones);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        for (NodoExpresion expresion : expresiones) {
            if (expresion == null) continue;
            String val = expresion.generarExpresion(generador);
            generador.emitirPrint(val);
        }
        if (saltoLinea) {
            generador.emitirSaltoLinea();
        }
    }
}
