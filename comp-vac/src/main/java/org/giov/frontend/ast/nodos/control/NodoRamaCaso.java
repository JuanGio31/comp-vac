package org.giov.frontend.ast.nodos.control;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.ScopeSemantico;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoRamaCaso extends NodoAST {
    private final NodoExpresion valor;
    private final List<NodoSentencia> bloque;

    public NodoRamaCaso(Posicion posicion, NodoExpresion valor, List<NodoSentencia> bloque) {
        super(posicion);
        this.valor = valor;
        this.bloque = listaInmutable(bloque);
    }

    public NodoExpresion getValor() {
        return valor;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // El cuerpo de la rama se analiza en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return validar(ctx, null);
    }

    public Tipo validar(ColeccionContext ctx, Tipo tipoSelector) {
        try (ScopeSemantico scope = ctx.abrirScope(
                "caso@" + getLinea() + ":" + getColumna())) {
            if (valor != null) {
                Tipo tipoValor = valor.analizarSemantica(ctx);
                if (tipoSelector != null && !tipoSelector.esError() && tipoValor != null && !tipoValor.esError()
                        && !tipoSelector.esAsignableDesde(tipoValor)) {
                    ctx.reportar(valor, "Tipo de caso incompatible con el selector: se esperaba "
                            + tipoSelector.getNombre() + " pero se encontró " + tipoValor.getNombre());
                }
            }
            analizarLista(ctx, bloque);
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (valor != null) resultado.add(valor);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }

}
