package org.giov.frontend.types.especiales;

import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.Tipo;

public class TipoError extends Tipo {
    public static final TipoError INSTANCIA = new TipoError("error", CategoriaTipo.ERROR);

    private TipoError(String nombre, CategoriaTipo cat) {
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
    public boolean esError() {
        return true;
    }
}
