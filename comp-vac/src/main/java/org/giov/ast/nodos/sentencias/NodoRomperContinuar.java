package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoRomperContinuar extends NodoSentencia {
    private final boolean esRomper;

    public NodoRomperContinuar(Posicion posicion, boolean esRomper) {
        super(posicion);
        this.esRomper = esRomper;
    }

    public boolean isRomper() {
        return esRomper;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (esRomper) {
            if (!ctx.enBucle() && !ctx.enSeleccion()) {
                ctx.reportar(this, "Sentencia romper fuera de un ciclo o selección");
            }
        } else if (!ctx.enBucle()) {
            ctx.reportar(this, "Sentencia continuar fuera de un ciclo");
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String destino = esRomper
                ? generador.etiquetaSalidaActual()
                : generador.etiquetaContinuarActual();
        if (destino == null) {
            throw new IllegalStateException("No hay etiqueta destino para "
                    + (esRomper ? "romper" : "continuar"));
        }
        generador.emitirSalto(destino);
    }
}
