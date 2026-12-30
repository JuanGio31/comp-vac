package org.giov.tipos.especiales;

import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Tipo;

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
