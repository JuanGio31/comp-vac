package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoSentenciaExpr extends NodoSentencia {
    private final NodoExpresion expresion;

    public NodoSentenciaExpr(Posicion posicion, NodoExpresion expresion) {
        super(posicion);
        this.expresion = expresion;
    }

    public NodoExpresion getExpresion() {
        return expresion;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (expresion == null) return registrarTipo(ctx, ctx.voidType());
        return registrarTipo(ctx, expresion.analizarSemantica(ctx));
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        if (expresion != null) {
            expresion.generarExpresion(generador);
        }
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of(expresion);
    }
}
