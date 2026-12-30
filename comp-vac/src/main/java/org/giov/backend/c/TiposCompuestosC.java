package org.giov.backend.c;

import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.TipoCompuesto;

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
        Tipo tipo = resolverTipo(nombreTipo);
        if (tipo == null) {
            throw new IllegalArgumentException(
                    "Tipo compuesto no resuelto para reserva en heap: " + nombreTipo);
        }
        if (!(tipo instanceof TipoCompuesto compuesto)) {
            throw new IllegalArgumentException(
                    "El tipo " + nombreTipo + " no es un tipo compuesto y no admite sizeOf.");
        }
        return Math.max(compuesto.nombresCampos().size(), 1);
    }

    private TipoCompuesto resolverCompuesto(String nombreTipo) {
        Tipo tipo = resolverTipo(nombreTipo);
        return tipo instanceof TipoCompuesto compuesto ? compuesto : null;
    }

    private Tipo resolverTipo(String nombreTipo) {
        if (contexto == null || nombreTipo == null) return null;
        Tipo tipo = contexto.tablaTipos().get(nombreTipo);
        if (tipo == null) {
            int punto = nombreTipo.lastIndexOf('.');
            if (punto >= 0) {
                tipo = contexto.tablaTipos().get(nombreTipo.substring(punto + 1));
            }
        }
        return tipo;
    }
}