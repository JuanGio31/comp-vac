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

public class NodoPara extends NodoSentencia {
    private final NodoSentencia inicializacion;
    private final NodoExpresion condicion;
    private final NodoSentencia actualizacion;
    private final List<NodoSentencia> bloque;

    public NodoPara(Posicion posicion, NodoSentencia inicializacion, NodoExpresion condicion,
                    NodoSentencia actualizacion, List<NodoSentencia> bloque) {
        super(posicion);
        this.inicializacion = inicializacion;
        this.condicion = condicion;
        this.actualizacion = actualizacion;
        this.bloque = listaInmutable(bloque);
    }

    public NodoSentencia getInicializacion() {
        return inicializacion;
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public NodoSentencia getActualizacion() {
        return actualizacion;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // El cuerpo del bucle se analiza en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        try (ScopeSemantico scope = ctx.abrirScope(
                "para@" + getLinea() + ":" + getColumna())) {
            if (inicializacion != null) inicializacion.analizarSemantica(ctx);
            if (condicion != null) {
                Tipo tipoCondicion = condicion.analizarSemantica(ctx);
                ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion, "para");
            }
            ctx.entrarBucle();
            try {
                if (actualizacion != null) actualizacion.analizarSemantica(ctx);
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
        if (inicializacion != null) resultado.add(inicializacion);
        if (condicion != null) resultado.add(condicion);
        if (actualizacion != null) resultado.add(actualizacion);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            if (inicializacion != null) {
                inicializacion.generarCodigo(generador);
            }
            String lInicio = generador.nuevaEtiqueta();
            String lAct = generador.nuevaEtiqueta();
            String lFin = generador.nuevaEtiqueta();

            generador.apilarSalida(lFin);
            generador.apilarContinuar(lAct);
            try {
                generador.emitirEtiqueta(lInicio);
                if (condicion != null) {
                    String cond = condicion.generarExpresion(generador);
                    generador.emitirSiFalso(cond, lFin);
                }
                for (NodoSentencia sentencia : bloque) {
                    if (sentencia != null) {
                        sentencia.generarCodigo(generador);
                    }
                }
                generador.emitirEtiqueta(lAct);
                if (actualizacion != null) {
                    actualizacion.generarCodigo(generador);
                }
                generador.emitirSalto(lInicio);
                generador.emitirEtiqueta(lFin);
            } finally {
                generador.desapilarContinuar();
                generador.desapilarSalida();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }
}
