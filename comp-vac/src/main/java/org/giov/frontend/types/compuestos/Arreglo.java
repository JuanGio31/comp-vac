package org.giov.frontend.types.compuestos;

import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.especiales.TipoNulo;

import java.util.List;

public class Arreglo extends Tipo {
    private final Tipo tipoElemento;
    private final List<Integer> dimensiones;

    public Arreglo(Tipo tipoElemento, List<Integer> dimensiones) {
        super(defNombre(tipoElemento, dimensiones), CategoriaTipo.ARREGLO);
        this.tipoElemento = tipoElemento;
        this.dimensiones = dimensiones;
    }

    private static String defNombre(Tipo elemento, List<Integer> dimensiones) {
        StringBuilder sb = new StringBuilder(elemento.getNombre());
        for (int d : dimensiones) sb.append("[").append(d).append("]");
        return sb.toString();
    }

    @Override
    public int size() {
        int total = tipoElemento.size();
        for (int d : dimensiones) total *= d;
        return total;
    }

    @Override
    public int alignOf() {
        return tipoElemento.alignOf();
    }

    public Tipo getTipoElemento() {
        return tipoElemento;
    }

    public List<Integer> getDimensiones() {
        return dimensiones;
    }

    @Override
    public boolean esAsignableDesde(Tipo origen) {
        if (origen == null) return false;
        if (esError() || origen.esError()) return true;
        if (this == origen) return true;
        if (origen instanceof TipoNulo) return true;
        if (nombre != null && nombre.equals(origen.getNombre())) return true;
        if (origen instanceof Arreglo otro) {
            return dimensiones.size() == otro.dimensiones.size()
                    && tipoElemento.esAsignableDesde(otro.tipoElemento);
        }
        return false;
    }
}
