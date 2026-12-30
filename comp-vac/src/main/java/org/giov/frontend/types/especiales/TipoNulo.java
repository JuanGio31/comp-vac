package org.giov.frontend.types.especiales;

import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.TablaTipos;
import org.giov.frontend.types.Tipo;

/**
 * Tipo interno para el literal {@code null}. No se registra en {@link TablaTipos}
 * porque solo puede aparecer como resultado de validar una expresión.
 */
public class TipoNulo extends Tipo {
    public static final TipoNulo INSTANCIA = new TipoNulo("null", CategoriaTipo.NULO);

    private TipoNulo(String nombre, CategoriaTipo cat) {
        super(nombre, cat);
    }

    @Override
    public int size() {
        return 0;
    }

    @Override
    public int alignOf() {
        return 1;
    }

    @Override
    public boolean esAsignableDesde(Tipo origen) {
        if (origen == null) return false;
        if (esError() || origen.esError()) return true;
        return origen instanceof TipoNulo;
    }
}
