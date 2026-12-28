package org.giov.ri.c;

import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;

final class TiposCompuestosC {

    private final ColeccionContext contexto;

    TiposCompuestosC(ColeccionContext contexto) {
        this.contexto = contexto;
    }

    Tipo buscarCampo(String nombreTipo, String campo) {
        TipoCompuesto compuesto = resolverCompuesto(nombreTipo);
        return compuesto == null || campo == null ? null : compuesto.buscarCampo(campo);
    }

    int offsetCampo(String nombreTipo, String campo) {
        TipoCompuesto compuesto = resolverCompuesto(nombreTipo);
        if (compuesto == null || campo == null) return 0;
        int offset = 0;
        for (String nombre : compuesto.nombresCampos()) {
            if (nombre.equals(campo)) return offset;
            offset++;
        }
        return 0;
    }

    int tamanoEnCeldas(String nombreTipo) {
        TipoCompuesto compuesto = resolverCompuesto(nombreTipo);
        if (compuesto == null) {
            throw new IllegalArgumentException(
                    "Tipo compuesto no resuelto para reserva en heap: " + nombreTipo);
        }
        return Math.max(compuesto.nombresCampos().size(), 1);
    }

    private TipoCompuesto resolverCompuesto(String nombreTipo) {
        if (contexto == null || nombreTipo == null) return null;
        Tipo tipo = contexto.tablaTipos().get(nombreTipo);
        if (tipo == null) {
            int punto = nombreTipo.lastIndexOf('.');
            if (punto >= 0) {
                tipo = contexto.tablaTipos().get(nombreTipo.substring(punto + 1));
            }
        }
        return tipo instanceof TipoCompuesto compuesto ? compuesto : null;
    }
}