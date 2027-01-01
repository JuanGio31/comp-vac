package org.giov.frontend.types.primitivos;

import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.TablaTipos;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.especiales.TipoNulo;

public class Primitivo extends Tipo {
    private final int bytes;

    public Primitivo(String nombre, int bytes) {
        super(nombre, CategoriaTipo.PRIMITIVO);
        this.bytes = bytes;
    }

    @Override
    public int size() {
        return bytes;
    }

    @Override
    public boolean esPrimitivo() {
        return true;
    }

    @Override
    public boolean esNumerico() {
        return "char".equals(nombre) || "int".equals(nombre) || "double".equals(nombre);
    }

    @Override
    public boolean esBooleano() {
        return "bool".equals(nombre);
    }

    @Override
    public boolean esAsignableDesde(Tipo origen) {
        if (origen == null) return false;
        if (esError() || origen.esError()) return true;
        if (this == origen) return true;
        if (origen instanceof TipoNulo) return "String".equals(nombre);
        if (origen instanceof Primitivo primitivo) {
            if (esNumerico() && primitivo.esNumerico()) {
                return rangoNumerico() >= primitivo.rangoNumerico();
            }
            return nombre != null && nombre.equals(primitivo.nombre);
        }
        return nombre != null && nombre.equals(origen.getNombre());
    }

    private int rangoNumerico() {
        return switch (nombre) {
            case "char" -> 0;
            case "int" -> 1;
            case "double" -> 2;
            default -> -1;
        };
    }

    @Override
    public Tipo promoverCon(Tipo otro, TablaTipos tabla) {
        if (otro == null || !esNumerico() || !otro.esNumerico()) return null;
        if ("double".equals(nombre) || "double".equals(otro.getNombre())) {
            return tabla.get("double");
        }
        return tabla.get("int");
    }

    @Override
    public Tipo tipoAritmetico(String operador, Tipo otro, TablaTipos tabla) {
        if (otro == null) return null;
        if (esError() || otro.esError()) return tabla.error();
        if (otro.esCompuesto()) return null;

        if ("+".equals(operador)) {
            if ("String".equals(nombre) || "String".equals(otro.getNombre())) {
                return tabla.get("String");
            }
            if ("char".equals(nombre) && "char".equals(otro.getNombre())) {
                return tabla.get("String");
            }
        }

        return promoverCon(otro, tabla);
    }
}
