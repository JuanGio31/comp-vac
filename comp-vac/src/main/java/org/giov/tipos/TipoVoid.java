package org.giov.tipos;

public class TipoVoid extends Tipo {
    public static final TipoVoid INSTANCIA = new TipoVoid("void", CategoriaTipo.VOID);

    private TipoVoid(String nombre, CategoriaTipo cat) {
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
        return origen instanceof TipoVoid;
    }
}
