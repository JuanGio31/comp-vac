package org.giov.ast.nodos.control;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ScopeSemantico;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoMientras extends NodoSentencia {
    private final NodoExpresion condicion;
    private final List<NodoSentencia> bloque;
    private final boolean esHacerMientras;

    public NodoMientras(Posicion posicion, NodoExpresion condicion, List<NodoSentencia> bloque,
                        boolean esHacerMientras) {
        super(posicion);
        this.condicion = condicion;
        this.bloque = listaInmutable(bloque);
        this.esHacerMientras = esHacerMientras;
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    public boolean isHacerMientras() {
        return esHacerMientras;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // El cuerpo del bucle se analiza en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        try (ScopeSemantico scope = ctx.abrirScope(
                "mientras@" + getLinea() + ":" + getColumna())) {
            if (condicion != null) {
                Tipo tipoCondicion = condicion.analizarSemantica(ctx);
                ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion,
                        esHacerMientras ? "hacer-mientras" : "mientras");
            }
            ctx.entrarBucle();
            try {
                analizarLista(ctx, bloque);
            } finally {
                ctx.salirBucle();
            }
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (condicion != null) resultado.add(condicion);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String lInicio = generador.nuevaEtiqueta();
        String lCond = esHacerMientras ? generador.nuevaEtiqueta() : lInicio;
        String lFin = generador.nuevaEtiqueta();

        generador.apilarSalida(lFin);
        generador.apilarContinuar(lCond);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            if (esHacerMientras) {
                generador.emitirEtiqueta(lInicio);
                for (NodoSentencia sentencia : bloque) {
                    if (sentencia != null) {
                        sentencia.generarCodigo(generador);
                    }
                }
                generador.emitirEtiqueta(lCond);
                String cond = condicion.generarExpresion(generador);
                generador.emitirSiVerdadero(cond, lInicio);
            } else {
                generador.emitirEtiqueta(lInicio);
                String cond = condicion.generarExpresion(generador);
                generador.emitirSiFalso(cond, lFin);
                for (NodoSentencia sentencia : bloque) {
                    if (sentencia != null) {
                        sentencia.generarCodigo(generador);
                    }
                }
                generador.emitirSalto(lInicio);
            }
            generador.emitirEtiqueta(lFin);
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        } finally {
            generador.desapilarContinuar();
            generador.desapilarSalida();
        }
    }
}
