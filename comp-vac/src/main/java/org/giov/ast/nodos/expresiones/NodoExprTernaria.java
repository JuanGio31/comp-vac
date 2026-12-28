package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String cond = condicion.generarExpresion(generador);
        String lFalso = generador.nuevaEtiqueta();
        String lFin = generador.nuevaEtiqueta();
        String temp = generador.nuevoTemporal();

        generador.emitirSiFalso(cond, lFalso);
        generador.emitirAsignacion(exprVerdadera.generarExpresion(generador), temp);
        generador.emitirSalto(lFin);
        generador.emitirEtiqueta(lFalso);
        generador.emitirAsignacion(exprFalsa.generarExpresion(generador), temp);
        generador.emitirEtiqueta(lFin);
        return temp;
    }
}
