package org.giov.ast.nodos.control;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ir.Generador3CD;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoSi extends NodoSentencia {
    private final NodoExpresion condicion;
    private final List<NodoSentencia> ramaVerdadera;
    private final List<NodoSentencia> ramaFalsa;

    public NodoSi(Posicion posicion, NodoExpresion condicion, List<NodoSentencia> ramaVerdadera,
                  List<NodoSentencia> ramaFalsa) {
        super(posicion);
        this.condicion = condicion;
        this.ramaVerdadera = listaInmutable(ramaVerdadera);
        this.ramaFalsa = listaInmutable(ramaFalsa);
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public List<NodoSentencia> getRamaVerdadera() {
        return ramaVerdadera;
    }

    public List<NodoSentencia> getRamaFalsa() {
        return ramaFalsa;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Las ramas locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (condicion != null) {
            Tipo tipoCondicion = condicion.analizarSemantica(ctx);
            ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion, "si");
        }
        analizarEnScope(ctx, "si-verdadero@" + getLinea() + ":" + getColumna(), ramaVerdadera);
        analizarEnScope(ctx, "si-falso@" + getLinea() + ":" + getColumna(), ramaFalsa);
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (condicion != null) resultado.add(condicion);
        resultado.addAll(ramaVerdadera);
        resultado.addAll(ramaFalsa);
        return List.copyOf(resultado);
    }
}
