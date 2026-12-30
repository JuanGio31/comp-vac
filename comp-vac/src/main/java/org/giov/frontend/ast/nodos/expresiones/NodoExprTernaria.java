package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.List;

public class NodoExprTernaria extends NodoExpresion {
    private final NodoExpresion condicion;
    private final NodoExpresion exprVerdadera;
    private final NodoExpresion exprFalsa;

    public NodoExprTernaria(Posicion posicion, NodoExpresion condicion,
                            NodoExpresion exprVerdadera, NodoExpresion exprFalsa) {
        super(posicion);
        this.condicion = condicion;
        this.exprVerdadera = exprVerdadera;
        this.exprFalsa = exprFalsa;
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public NodoExpresion getExprVerdadera() {
        return exprVerdadera;
    }

    public NodoExpresion getExprFalsa() {
        return exprFalsa;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoCondicion = condicion.analizarSemantica(ctx);
        ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion, "expresión ternaria");

        Tipo tipoVerdadera = exprVerdadera.analizarSemantica(ctx);
        Tipo tipoFalsa = exprFalsa.analizarSemantica(ctx);
        Tipo comun = ctx.comprobadorTipos().tipoComun(
                this, tipoVerdadera, tipoFalsa, "la expresión ternaria");
        return registrarTipo(ctx, comun);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of(condicion, exprVerdadera, exprFalsa);
    }

}
