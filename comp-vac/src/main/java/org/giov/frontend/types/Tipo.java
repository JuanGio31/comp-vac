package org.giov.frontend.types;

public abstract class Tipo {
    protected final String nombre;
    protected final CategoriaTipo categoriaTipo;

    protected Tipo(String nombre, CategoriaTipo categoriaTipo) {
        this.nombre = nombre;
        this.categoriaTipo = categoriaTipo;
    }

    public abstract int size();

    /*
    Alineación natural
     */
    public int alignOf() {
        return size();
    }

    public String getNombre() {
        return nombre;
    }

    public CategoriaTipo getCategoria() {
        return categoriaTipo;
    }

    public boolean esError() {
        return categoriaTipo == CategoriaTipo.ERROR;
    }

    public boolean esNumerico() {
        return false;
    }

    public boolean esPrimitivo() {
        return false;
    }

    public boolean esBooleano() {
        return false;
    }

    public boolean esVoid() {
        return categoriaTipo == CategoriaTipo.VOID;
    }

    public boolean esCompuesto() {
        return false;
    }

    /**
     * Indica si un valor de tipo {@code origen} puede asignarse implícitamente
     * a este tipo (destino).
     */
    public boolean esAsignableDesde(Tipo origen) {
        if (origen == null) return false;
        if (esError() || origen.esError()) return true;
        if (this == origen) return true;
        return nombre != null && nombre.equals(origen.getNombre());
    }

    /**
     * Calcula la promoción numérica entre este tipo y {@code otro}, usando los
     * tipos canónicos de {@code tabla}. Devuelve {@code null} si no aplica.
     */
    public Tipo promoverCon(Tipo otro, TablaTipos tabla) {
        return null;
    }

    /**
     * Calcula el tipo resultado de una operación aritmética binaria. Devuelve
     * {@code null} si la combinación no es válida.
     */
    public Tipo tipoAritmetico(String operador, Tipo otro, TablaTipos tabla) {
        if (otro == null) return null;
        if (esError() || otro.esError()) return tabla.error();
        if (esCompuesto() || otro.esCompuesto()) return null;
        if (otro.esPrimitivo()) {
            return otro.tipoAritmetico(operador, this, tabla);
        }
        return null;
    }

    /**
     * Calcula el tipo común entre este tipo y {@code otro}, usado por ejemplo
     * en el operador ternario. Devuelve {@code null} si no son compatibles.
     */
    public Tipo tipoComunCon(Tipo otro, TablaTipos tabla) {
        if (otro == null) return this;
        if (esError()) return otro;
        if (otro.esError()) return this;
        Tipo promovido = promoverCon(otro, tabla);
        if (promovido != null) return promovido;
        if (esAsignableDesde(otro)) return this;
        if (otro.esAsignableDesde(this)) return otro;
        return null;
    }
}
