package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoBloque extends NodoSentencia {
    private final List<NodoSentencia> sentencias;

    public NodoBloque(Posicion posicion, List<NodoSentencia> sentencias) {
        super(posicion);
        this.sentencias = listaInmutable(sentencias);
    }

    public List<NodoSentencia> getSentencias() {
        return sentencias;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Los bloques locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        analizarEnScope(ctx, "bloque@" + getLinea() + ":" + getColumna(), hijos());
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            for (NodoSentencia sentencia : sentencias) {
                if (sentencia != null) {
                    sentencia.generarCodigo(generador);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }
    
    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(sentencias);
    }
}
